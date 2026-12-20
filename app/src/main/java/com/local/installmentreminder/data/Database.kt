package com.local.installmentreminder.data

import androidx.room.*
import kotlinx.coroutines.flow.Flow

@Entity(tableName="loans")
data class LoanRow(@PrimaryKey val id:String,val title:String,val amount:Long,val count:Int,val first:Long,val anchor:Int,val createdAt:Long,val updatedAt:Long)
@Entity(tableName="installments",foreignKeys=[ForeignKey(entity=LoanRow::class,parentColumns=["id"],childColumns=["loanId"],onDelete=ForeignKey.CASCADE)],indices=[Index(value=["loanId","sequence"],unique=true),Index(value=["paid","due"])])
data class InstallmentRow(@PrimaryKey val id:String,val loanId:String,val sequence:Int,val due:Long,val anchor:Int,val paid:Boolean,val paidAt:Long?,val source:String,val amountOverride:Long?=null)
@Entity(tableName="policies")
data class PolicyRow(@PrimaryKey val scope:String,val hour:Int,val minute:Int,val offset:Int,@ColumnInfo(defaultValue="24") val intervalHours:Int=24)
@Entity(tableName="settings")
data class SettingsRow(@PrimaryKey val id:Int=1,val lastBackupAt:Long?=null,val onboarded:Boolean=false,@ColumnInfo(defaultValue="'SYSTEM'") val themeMode:String="SYSTEM")
@Entity(tableName="scheduler")
data class SchedulerRow(@PrimaryKey val id:Int=1,val dirty:Long=0,val applied:Long=0,val lastRun:Long?=null,val error:String?=null)
@Entity(tableName="delivery",primaryKeys=["day","minute"])
data class DeliveryRow(val day:Long,val minute:Int,val sentAt:Long)
@Dao
interface AppDao {
 @Query("SELECT * FROM loans") suspend fun loans():List<LoanRow>
 @Query("SELECT * FROM installments ORDER BY sequence") suspend fun installments():List<InstallmentRow>
 @Query("SELECT * FROM policies") suspend fun policies():List<PolicyRow>
 @Query("SELECT * FROM settings WHERE id=1") suspend fun settings():SettingsRow?
 @Query("SELECT * FROM scheduler WHERE id=1") suspend fun scheduler():SchedulerRow?
 @Query("SELECT * FROM scheduler WHERE id=1") fun changes():Flow<SchedulerRow?>
 @Insert(onConflict=OnConflictStrategy.REPLACE) suspend fun putLoans(v:List<LoanRow>)
 @Insert(onConflict=OnConflictStrategy.REPLACE) suspend fun putInstallments(v:List<InstallmentRow>)
 @Insert(onConflict=OnConflictStrategy.REPLACE) suspend fun putPolicies(v:List<PolicyRow>)
 @Insert(onConflict=OnConflictStrategy.REPLACE) suspend fun putSettings(v:SettingsRow)
 @Insert(onConflict=OnConflictStrategy.REPLACE) suspend fun putScheduler(v:SchedulerRow)
 @Insert(onConflict=OnConflictStrategy.REPLACE) suspend fun putDelivery(v:DeliveryRow)
 @Query("SELECT * FROM delivery WHERE day=:day AND minute=:minute") suspend fun delivery(day:Long,minute:Int):DeliveryRow?
 @Query("DELETE FROM loans WHERE id=:id") suspend fun deleteLoan(id:String)
 @Query("DELETE FROM policies WHERE scope=:id") suspend fun deletePolicy(id:String)
 @Query("DELETE FROM loans") suspend fun clearLoans()
 @Query("DELETE FROM policies") suspend fun clearPolicies()
 @Query("DELETE FROM delivery") suspend fun clearDelivery()
 @Query("DELETE FROM delivery WHERE day<:day") suspend fun trimDelivery(day:Long)
}
@Database(entities=[LoanRow::class,InstallmentRow::class,PolicyRow::class,SettingsRow::class,SchedulerRow::class,DeliveryRow::class],version=3,exportSchema=true)
abstract class AppDatabase:RoomDatabase() { abstract fun dao():AppDao }

/** Additive migration: preserves every existing loan, installment and setting. */
val MIGRATION_1_2 = object:androidx.room.migration.Migration(1,2) {
 override fun migrate(db:androidx.sqlite.db.SupportSQLiteDatabase) {
  db.execSQL("ALTER TABLE settings ADD COLUMN themeMode TEXT NOT NULL DEFAULT 'SYSTEM'")
 }
}

val MIGRATION_2_3 = object:androidx.room.migration.Migration(2,3) {
 override fun migrate(db:androidx.sqlite.db.SupportSQLiteDatabase) {
  db.execSQL("ALTER TABLE installments ADD COLUMN amountOverride INTEGER")
  db.execSQL("ALTER TABLE policies ADD COLUMN intervalHours INTEGER NOT NULL DEFAULT 24")
 }
}
