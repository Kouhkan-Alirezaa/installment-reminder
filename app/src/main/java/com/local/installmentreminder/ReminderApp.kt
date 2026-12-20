package com.local.installmentreminder

import android.app.Application
import androidx.room.Room
import com.local.installmentreminder.data.*
import com.local.installmentreminder.platform.*
import kotlinx.coroutines.*
import java.time.Clock

class ReminderApp:Application() {
 val scope=CoroutineScope(SupervisorJob()+Dispatchers.IO)
 lateinit var repo:Repository; private set
 lateinit var reminders:ReminderCoordinator; private set
 override fun onCreate() { super.onCreate()
  repo=Repository(Room.databaseBuilder(this,AppDatabase::class.java,"installments.db").addMigrations(MIGRATION_1_2,MIGRATION_2_3).build(),Clock.systemUTC())
  reminders=ReminderCoordinator(this,repo); reminders.createChannel(); reminders.ensureWorker()
  scope.launch { repo.init(); runCatching { reminders.reconcile() } }
 }
}
