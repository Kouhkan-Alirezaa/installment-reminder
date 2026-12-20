package com.local.installmentreminder

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.room.Room
import com.local.installmentreminder.domain.*
import com.local.installmentreminder.data.*
import kotlinx.coroutines.runBlocking
import org.junit.*
import org.junit.Assert.*
import org.junit.runner.RunWith
import java.time.Clock

@RunWith(AndroidJUnit4::class)
class RepositoryDeviceTest {
 private lateinit var db:AppDatabase
 private lateinit var repo:Repository
 @Before fun setup() { db=Room.inMemoryDatabaseBuilder(InstrumentationRegistry.getInstrumentation().targetContext,AppDatabase::class.java).build(); repo=Repository(db,Clock.systemUTC()); runBlocking{repo.init()} }
 @After fun close(){db.close()}
 private suspend fun create()=repo.create(Draft("وام آزمون",100000,12,PersianDate(1405,1,31),3))
 @Test fun createPayUndoDelete()=runBlocking {
  val id=create();var s=repo.snapshot();assertEquals(12,s.installments.size);assertEquals(900000L,s.remaining())
  val item=s.installments.first{!it.paid};repo.paid(item.id,true);repo.paid(item.id,true);assertEquals(800000L,repo.snapshot().remaining())
  repo.paid(item.id,false);s=repo.snapshot();assertEquals(900000L,s.remaining());assertNull(s.installments.first{it.id==item.id}.paidAt)
  repo.delete(id);assertTrue(repo.snapshot().installments.isEmpty())
 }
 @Test fun restoreRoundtripAndLedgerReset()=runBlocking {
  create();repo.policy("global",Policy(hour=18,offset=1));val s=repo.snapshot()
  val backup=BackupCodec.decode(BackupCodec.encode(s,java.time.Instant.now()))
  repo.dao.putDelivery(DeliveryRow(100,540,100));repo.delete(s.loans.first().id);repo.restore(backup)
  assertEquals(s,repo.snapshot());assertNull(repo.dao.delivery(100,540))
 }
 @Test fun invalidRestorePreservesData()=runBlocking {
  create();val before=repo.snapshot();try{repo.restore(before.copy(installments=emptyList()));fail()}catch(_:IllegalArgumentException){};assertEquals(before,repo.snapshot())
 }
 @Test fun titleAndDueChangePreservePaid()=runBlocking {
  val id=create();val before=repo.snapshot();repo.rename(id,"عنوان جدید");repo.changeDay(id,4,15);val after=repo.snapshot()
  assertEquals("عنوان جدید",after.loans[0].title)
  assertEquals(before.installments.filter{it.paid},after.installments.filter{it.paid})
  assertTrue(after.installments.filterNot{it.paid}.all{PersianCalendar.fromEpoch(it.due).day==15})
 }
 @Test fun policyInheritance()=runBlocking {
  val id=create();repo.policy(id,Policy(hour=18));repo.policy("global",Policy(hour=10));assertEquals(18,repo.snapshot().policy(id).hour)
  repo.policy(id,null);assertEquals(10,repo.snapshot().policy(id).hour)
 }
 @Test fun independentIcuCalendar() {
  val icu=android.icu.util.Calendar.getInstance(android.icu.util.TimeZone.getTimeZone("UTC"),android.icu.util.ULocale("fa_IR@calendar=persian"))
  for(y in 1390..1410) for(m in 1..12) {
   for(d in listOf(1,PersianCalendar.daysInMonth(y,m))) {
    val p=PersianDate(y,m,d); val epoch=PersianCalendar.toEpoch(p)
    icu.timeInMillis=epoch*86400000L
    assertEquals(y,icu.get(android.icu.util.Calendar.YEAR));assertEquals(m,icu.get(android.icu.util.Calendar.MONTH)+1);assertEquals(d,icu.get(android.icu.util.Calendar.DAY_OF_MONTH))
   }
  }
 }
 @Test fun reminderDeliveryAndLiveCancellation()=runBlocking {
  val context=InstrumentationRegistry.getInstrumentation().targetContext
  if(android.os.Build.VERSION.SDK_INT>=33) InstrumentationRegistry.getInstrumentation().uiAutomation.executeShellCommand("pm grant ${context.packageName} android.permission.POST_NOTIFICATIONS").close()
  val clock=Clock.fixed(java.time.Instant.parse("2026-10-22T12:00:00Z"),java.time.ZoneOffset.UTC)
  val fixed=Repository(db,clock); fixed.init()
  val l=fixed.create(Draft("تست اعلان",500,1,PersianDate(1405,7,30),0))
  fixed.policy("global",Policy(hour=0))
  val c=com.local.installmentreminder.platform.ReminderCoordinator(context,fixed)
  c.reconcile();val today=clock.instant().atZone(IRAN).toLocalDate().toEpochDay()
  assertNotNull(fixed.dao.delivery(today,0));c.reconcile()
  val nm=context.getSystemService(android.app.NotificationManager::class.java)
  assertEquals(1,nm.activeNotifications.count{it.id==(today*1440).toInt()})
  fixed.paid(fixed.snapshot().installments.first().id,true);c.reconcile()
  assertFalse(nm.activeNotifications.any{it.id==(today*1440).toInt()})
 }
 @Test fun sqliteRollback()=runBlocking {
  create();val before=repo.snapshot()
  try { db.runInTransaction(Runnable { db.openHelper.writableDatabase.execSQL("DELETE FROM loans");throw IllegalStateException("injected") }) }catch(_:IllegalStateException){}
  assertEquals(before,repo.snapshot())
 }
}
