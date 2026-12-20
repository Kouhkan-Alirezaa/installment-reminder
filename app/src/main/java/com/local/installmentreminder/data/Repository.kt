package com.local.installmentreminder.data

import androidx.room.withTransaction
import com.local.installmentreminder.domain.*
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.time.Clock

class Repository(val db:AppDatabase,val clock:Clock) {
 val mutex=Mutex()
 val dao=db.dao()
 suspend fun init() = mutex.withLock { db.withTransaction {
  if(dao.settings()==null) dao.putSettings(SettingsRow())
  if(dao.policies().none { it.scope=="global" }) dao.putPolicies(listOf(PolicyRow("global",9,0,0)))
  if(dao.scheduler()==null) dao.putScheduler(SchedulerRow())
 } }
 suspend fun snapshot():Snapshot = db.withTransaction { Snapshot(
  dao.loans().map { Loan(it.id,it.title,it.amount,it.count,it.first,it.anchor,it.createdAt,it.updatedAt) },
  dao.installments().map { Installment(it.id,it.loanId,it.sequence,it.due,it.anchor,it.paid,it.paidAt,it.source,it.amountOverride) },
  dao.policies().map { Policy(it.scope,it.hour,it.minute,it.offset,it.intervalHours) },
  (dao.settings() ?: SettingsRow()).let { Settings(it.lastBackupAt,it.onboarded,it.themeMode) }) }
 val snapshots:Flow<Snapshot> get()=dao.changes().map { snapshot() }.flowOn(kotlinx.coroutines.Dispatchers.IO)
 private suspend fun dirty() { val v=dao.scheduler()?:SchedulerRow(); dao.putScheduler(v.copy(dirty=v.dirty+1)) }
 private suspend fun write(s:Snapshot) {
  dao.clearLoans(); dao.clearPolicies()
  dao.putLoans(s.loans.map { LoanRow(it.id,it.title,it.amount,it.count,it.first,it.anchor,it.createdAt,it.updatedAt) })
  dao.putInstallments(s.installments.map { InstallmentRow(it.id,it.loanId,it.sequence,it.due,it.anchor,it.paid,it.paidAt,it.source,it.amountOverride) })
  dao.putPolicies(s.policies.map { PolicyRow(it.scope,it.hour,it.minute,it.offset,it.intervalHours) })
  dao.putSettings(SettingsRow(lastBackupAt=s.settings.lastBackupAt,onboarded=s.settings.onboarded,themeMode=s.settings.themeMode))
 }
 private suspend fun mutate(f:(Snapshot)->Snapshot) = mutex.withLock { db.withTransaction {
  val next=f(snapshot()); Rules.validate(next); write(next); dirty()
 } }
 suspend fun create(d:Draft):String {
  var id=""
  mutate { s -> val(l,rows)=Rules.create(d,clock.millis()); id=l.id; s.copy(loans=s.loans+l,installments=s.installments+rows,policies=s.policies+listOfNotNull(d.policy?.copy(scope=l.id))) }
  return id
 }
 suspend fun paid(id:String,value:Boolean)=mutate { s -> s.copy(installments=s.installments.map { if(it.id==id && it.paid!=value) it.copy(paid=value,paidAt=if(value)clock.millis() else null,source=if(value)"MANUAL" else "NONE",amountOverride=if(value)it.amountOverride else null) else it }) }
 suspend fun changeDay(loanId:String,start:Int,day:Int)=mutate { it.copy(installments=Rules.change(it.installments,loanId,start,day)) }
 suspend fun amount(id:String,value:Long)=mutate { Rules.changeAmount(it,id,value,clock.millis()) }
 suspend fun rename(id:String,title:String)=mutate { s -> s.copy(loans=s.loans.map { if(it.id==id) it.copy(title=title.trim(),updatedAt=clock.millis()) else it }) }
 suspend fun delete(id:String)=mutate { s -> s.copy(loans=s.loans.filterNot { it.id==id },installments=s.installments.filterNot { it.loanId==id },policies=s.policies.filterNot { it.scope==id }) }
 suspend fun policy(scope:String,p:Policy?)=mutate { s -> require(scope!="global" || p!=null); s.copy(policies=s.policies.filterNot { it.scope==scope }+listOfNotNull(p?.copy(scope=scope))) }
 suspend fun theme(mode:String)=mutate { it.copy(settings=it.settings.copy(themeMode=mode)) }
 suspend fun onboard()=mutate { it.copy(settings=it.settings.copy(onboarded=true)) }
 suspend fun backupSuccess()=mutate { it.copy(settings=it.settings.copy(lastBackupAt=clock.millis())) }
 suspend fun restore(s:Snapshot)=mutex.withLock { Rules.validate(s,backupLimits=true); db.withTransaction { write(s); dao.clearDelivery(); dirty() } }
}
