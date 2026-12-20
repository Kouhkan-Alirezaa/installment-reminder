package com.local.installmentreminder.platform

import android.Manifest
import android.app.*
import android.content.*
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.work.*
import com.local.installmentreminder.*
import com.local.installmentreminder.R
import com.local.installmentreminder.data.*
import com.local.installmentreminder.domain.*
import kotlinx.coroutines.*
import kotlinx.coroutines.sync.withLock
import java.time.*
import java.util.concurrent.TimeUnit

class ReminderCoordinator(private val context:Context,private val repo:Repository) {
 companion object { const val CHANNEL="installment_reminders"; const val GROUP_EXTRA="minute" }
 private val alarm=context.getSystemService(AlarmManager::class.java)
 private val nm=context.getSystemService(NotificationManager::class.java)
 fun createChannel() { nm.createNotificationChannel(NotificationChannel(CHANNEL,"یادآوری اقساط",NotificationManager.IMPORTANCE_DEFAULT).apply { description="یادآوری دوره‌ای تا ثبت پرداخت"; lockscreenVisibility=Notification.VISIBILITY_PRIVATE }) }
 fun notificationsAllowed():Boolean = NotificationManagerCompat.from(context).areNotificationsEnabled() && nm.getNotificationChannel(CHANNEL)?.importance!=NotificationManager.IMPORTANCE_NONE
 fun exactAllowed()=Build.VERSION.SDK_INT<31 || alarm.canScheduleExactAlarms()
 private fun pending(minute:Int):PendingIntent=PendingIntent.getBroadcast(context,minute,Intent(context,ReminderReceiver::class.java).putExtra(GROUP_EXTRA,minute),PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
 private fun schedule(minute:Int,whenAt:Instant) {
  val p=pending(minute)
  try { if(exactAllowed()) alarm.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP,whenAt.toEpochMilli(),p) else alarm.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP,whenAt.toEpochMilli(),p) }
  catch(_:SecurityException) { alarm.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP,whenAt.toEpochMilli(),p) }
 }
 suspend fun reconcile() = repo.mutex.withLock {
  createChannel(); val now=repo.clock.instant(); val today=now.atZone(IRAN).toLocalDate().toEpochDay(); val local=now.atZone(IRAN)
  val s=repo.snapshot(); val groups=Rules.currentGroups(s,today,local.hour*60+local.minute); val next=Rules.next(s,now)
  // Only active notifications need cancelling; next-day alarms use stable minute IDs.
  nm.activeNotifications.forEach { n -> val minute=n.notification.extras.getInt("ir_minute",-1); val day=n.notification.extras.getLong("ir_day",Long.MIN_VALUE); if(day!=today || groups[minute].isNullOrEmpty() || minute>local.hour*60+local.minute) nm.cancel(n.id) }
  val prefs=context.getSharedPreferences("alarm_cache",Context.MODE_PRIVATE)
  val prior=prefs.getStringSet("minutes",emptySet()).orEmpty().mapNotNull { it.toIntOrNull() }
  prior.filterNot { next.containsKey(it) }.forEach { alarm.cancel(pending(it)) }
  var error:String?=null
  try {
   groups.filterKeys { it<=local.hour*60+local.minute }.forEach { (minute,items) ->
    if(notificationsAllowed()) {
     val delivered=repo.dao.delivery(today,minute)!=null
     val notificationId=(today*1440+minute).toInt()
     val active=nm.activeNotifications.any { it.id==notificationId }
     // Respect a user's dismissed notification; update live data only if still active.
     if(!delivered || active) {
      val total=items.fold(0L) { a,i -> Math.addExact(a,s.amount(i)) }
      val overdue=items.count { it.due<today }
      val tap=PendingIntent.getActivity(context,minute,Intent(context,MainActivity::class.java).putExtra(GROUP_EXTRA,minute).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP),PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
      val public=NotificationCompat.Builder(context,CHANNEL).setSmallIcon(R.drawable.ic_app).setContentTitle("یادآوری اقساط").build()
      val notification=NotificationCompat.Builder(context,CHANNEL).setSmallIcon(R.drawable.ic_app)
       .setContentTitle("${fa(items.size)} قسط برای پیگیری دارید")
       .setContentText("مجموع ${money(total)} تومان؛ ${fa(overdue)} قسط عقب‌افتاده")
       .setContentIntent(tap).setAutoCancel(true).setOnlyAlertOnce(true).setSilent(delivered)
       .setVisibility(NotificationCompat.VISIBILITY_PRIVATE).setPublicVersion(public)
       .addExtras(android.os.Bundle().apply { putInt("ir_minute",minute); putLong("ir_day",today) }).build()
      nm.notify(notificationId,notification)
      if(!delivered) repo.dao.putDelivery(DeliveryRow(today,minute,now.toEpochMilli()))
     }
    } else error="NOTIFICATION_DISABLED"
   }
   next.forEach { (minute,time) -> schedule(minute,time) }
   prefs.edit().putStringSet("minutes",next.keys.map { it.toString() }.toSet()).apply()
   repo.dao.trimDelivery(today-400)
   val state=repo.dao.scheduler()?:SchedulerRow()
   repo.dao.putScheduler(state.copy(applied=state.dirty,lastRun=now.toEpochMilli(),error=error))
  } catch(_:Exception) { val state=repo.dao.scheduler()?:SchedulerRow(); repo.dao.putScheduler(state.copy(lastRun=now.toEpochMilli(),error="SCHEDULER_ERROR")); throw IllegalStateException("یادآوری نیاز به بازبینی دارد") }
 }
 fun cancelNotifications() { nm.cancelAll() }
 fun ensureWorker() {
  WorkManager.getInstance(context).enqueueUniquePeriodicWork("reminder-reconcile",ExistingPeriodicWorkPolicy.KEEP,PeriodicWorkRequestBuilder<ReminderWorker>(12,TimeUnit.HOURS).build())
 }
}
class ReminderReceiver:BroadcastReceiver() {
 override fun onReceive(context:Context,intent:Intent) {
  val pending=goAsync(); val app=context.applicationContext as ReminderApp
  app.scope.launch { try { withTimeout(8500) { app.repo.init(); app.reminders.reconcile() } } catch(_:Exception) { WorkManager.getInstance(context).enqueue(OneTimeWorkRequestBuilder<ReminderWorker>().build()) } finally { pending.finish() } }
 }
}
class SystemReceiver:BroadcastReceiver() {
 override fun onReceive(context:Context,intent:Intent) {
  if(intent.action !in setOf(Intent.ACTION_BOOT_COMPLETED,Intent.ACTION_TIME_CHANGED,Intent.ACTION_TIMEZONE_CHANGED,Intent.ACTION_MY_PACKAGE_REPLACED)) return
  WorkManager.getInstance(context).enqueueUniqueWork("system-reconcile",ExistingWorkPolicy.REPLACE,OneTimeWorkRequestBuilder<ReminderWorker>().build())
 }
}
class ReminderWorker(context:Context,params:WorkerParameters):CoroutineWorker(context,params) {
 override suspend fun doWork():Result { val app=applicationContext as ReminderApp; return try { app.repo.init(); app.reminders.reconcile(); Result.success() } catch(_:Exception) { Result.retry() } }
}
