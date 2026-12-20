package com.local.installmentreminder.domain

import java.time.*
import java.util.UUID

val IRAN:ZoneId = ZoneId.of("Asia/Tehran")
data class Loan(val id:String=UUID.randomUUID().toString(),val title:String,val amount:Long,val count:Int,val first:Long,val anchor:Int,val createdAt:Long,val updatedAt:Long)
data class Installment(val id:String=UUID.randomUUID().toString(),val loanId:String,val sequence:Int,val due:Long,val anchor:Int,val paid:Boolean=false,val paidAt:Long?=null,val source:String="NONE",val amountOverride:Long?=null)
data class Policy(val scope:String="global",val hour:Int=9,val minute:Int=0,val offset:Int=0,val intervalHours:Int=24) { val minuteOfDay get()=hour*60+minute }
data class Settings(val lastBackupAt:Long?=null,val onboarded:Boolean=false,val themeMode:String="SYSTEM")
data class Snapshot(val loans:List<Loan> = emptyList(),val installments:List<Installment> = emptyList(),val policies:List<Policy> = listOf(Policy()),val settings:Settings=Settings()) {
 fun policy(loanId:String)=policies.firstOrNull { it.scope==loanId } ?: policies.first { it.scope=="global" }
 fun amount(i:Installment):Long=i.amountOverride ?: loans.first { it.id==i.loanId }.amount
 fun remaining(loanId:String?=null):Long = installments.filter { !it.paid && (loanId==null || it.loanId==loanId) }.fold(0L) { sum,i -> Math.addExact(sum,amount(i)) }
}
data class Draft(val title:String,val amount:Long,val count:Int,val first:PersianDate,val initialPaid:Int,val policy:Policy?=null)
object Rules {
 fun create(d:Draft,now:Long):Pair<Loan,List<Installment>> {
  require(d.title.trim().length in 1..80) { "عنوان باید بین ۱ تا ۸۰ نویسه باشد" }
  require(d.amount>0) { "مبلغ باید مثبت باشد" }; require(d.count in 1..1200) { "تعداد اقساط باید بین ۱ تا ۱۲۰۰ باشد" }
  require(d.initialPaid in 0..d.count) { "تعداد پرداخت‌شده معتبر نیست" }; Math.multiplyExact(d.amount,d.count.toLong())
  val l=Loan(title=d.title.trim(),amount=d.amount,count=d.count,first=PersianCalendar.toEpoch(d.first),anchor=d.first.day,createdAt=now,updatedAt=now)
  return l to (1..d.count).map { n -> Installment(loanId=l.id,sequence=n,due=PersianCalendar.monthly(d.first,n-1),anchor=d.first.day,paid=n<=d.initialPaid,source=if(n<=d.initialPaid)"IMPORTED_INITIAL" else "NONE") }
 }
 fun change(items:List<Installment>,loanId:String,start:Int,day:Int):List<Installment> {
  require(day in 1..31); require(items.any { it.loanId==loanId && it.sequence==start && !it.paid }) { "قسط شروع باید پرداخت‌نشده باشد" }
  return items.map { if(it.loanId==loanId && !it.paid && it.sequence>=start) it.copy(due=PersianCalendar.changeDay(it.due,day),anchor=day) else it }
 }
 fun changeAmount(s:Snapshot,id:String,amount:Long,now:Long):Snapshot {
  require(amount>0) { "مبلغ باید مثبت باشد" }
  require(s.loans.any { it.id==id })
  require(s.installments.any { it.loanId==id && !it.paid }) { "این وام قسط پرداخت‌نشده ندارد" }
  val updated=s.copy(loans=s.loans.map { if(it.id==id)it.copy(amount=amount,updatedAt=now) else it },
   installments=s.installments.map { if(it.loanId!=id)it else if(it.paid)it.copy(amountOverride=s.amount(it)) else it.copy(amountOverride=null) })
  validate(updated);return updated
 }
 fun slots(p:Policy):List<Int> {
  require(p.intervalHours in setOf(3,12,24))
  val step=p.intervalHours*60;return (p.minuteOfDay%step until 1440 step step).toList()
 }
 private fun eligible(i:Installment,p:Policy,day:Long,minute:Int):Boolean {
  val start=i.due-p.offset
  return !i.paid && (day>start || (day==start && minute>=p.minuteOfDay))
 }
 fun groups(s:Snapshot,day:Long):Map<Int,List<Installment>> {
  val result=linkedMapOf<Int,MutableList<Installment>>()
  s.installments.filterNot { it.paid }.forEach { i -> val p=s.policy(i.loanId)
   slots(p).filter { eligible(i,p,day,it) }.forEach { m -> result.getOrPut(m){mutableListOf()}.add(i) }
  }
  return result
 }
 /** Catch up only the latest elapsed slot per installment, never a backlog of missed alerts. */
 fun currentGroups(s:Snapshot,day:Long,minute:Int):Map<Int,List<Installment>> {
  val result=linkedMapOf<Int,MutableList<Installment>>()
  s.installments.filterNot { it.paid }.forEach { i -> val p=s.policy(i.loanId)
   val latest=slots(p).lastOrNull { it<=minute && eligible(i,p,day,it) }
   if(latest!=null)result.getOrPut(latest){mutableListOf()}.add(i)
  }
  return result
 }
 fun next(s:Snapshot,now:Instant):Map<Int,Instant> {
  val today=now.atZone(IRAN).toLocalDate().toEpochDay();val result=mutableMapOf<Int,Instant>()
  s.installments.filterNot { it.paid }.forEach { i -> val p=s.policy(i.loanId);val start=i.due-p.offset
   slots(p).forEach { m ->
    var day=maxOf(today,start)
    if(day==start && m<p.minuteOfDay)day++
    var time=LocalDate.ofEpochDay(day).atTime(m/60,m%60).atZone(IRAN).toInstant()
    if(!time.isAfter(now)) { day++;time=LocalDate.ofEpochDay(day).atTime(m/60,m%60).atZone(IRAN).toInstant() }
    val prior=result[m];if(prior==null || time.isBefore(prior))result[m]=time
   }
  }
  return result
 }
 fun validate(s:Snapshot,backupLimits:Boolean=false) {
  fun time(v:Long?) { require(v==null || v in 0L..7258118400000L) { "زمان ثبت نامعتبر است" } }
  time(s.settings.lastBackupAt)
  require(s.settings.themeMode in setOf("SYSTEM","LIGHT","DARK")) { "حالت نمایش نامعتبر است" }
  require(!backupLimits || (s.installments.size<=100000 && s.loans.size<=100000)) { "حداکثر ۱۰۰هزار قسط پشتیبانی می‌شود" }
  fun uuid(id:String) { require(UUID.fromString(id).toString()==id) { "شناسه نامعتبر" } }
  require(s.loans.map { it.id }.toSet().size==s.loans.size); require(s.installments.map { it.id }.toSet().size==s.installments.size)
  val loans=s.loans.associateBy { it.id }
  s.loans.forEach { l -> uuid(l.id); time(l.createdAt); time(l.updatedAt); require(l.title.trim().length in 1..80 && l.amount>0 && l.count in 1..1200 && l.anchor in 1..31); PersianCalendar.toEpoch(PersianCalendar.fromEpoch(l.first)) }
  s.installments.forEach { i ->
   uuid(i.id); time(i.paidAt); require(i.amountOverride==null || i.amountOverride>0) { "مبلغ قسط نامعتبر است" }; val l=loans[i.loanId] ?: error("قسط بدون وام")
   require(i.sequence in 1..l.count && i.anchor in 1..31); PersianCalendar.toEpoch(PersianCalendar.fromEpoch(i.due))
   require(when { !i.paid -> i.paidAt==null && i.source=="NONE"; i.source=="MANUAL" -> i.paidAt!=null; i.source=="IMPORTED_INITIAL" -> i.paidAt==null; else -> false }) { "وضعیت پرداخت ناسازگار" }
  }
  val grouped=s.installments.groupBy { it.loanId }
  s.loans.forEach { l -> val rows=grouped[l.id].orEmpty(); require(rows.size==l.count && rows.map { it.sequence }.toSet().size==l.count) { "تعداد یا شماره اقساط ناسازگار است" } }
  require(s.policies.map { it.scope }.toSet().size==s.policies.size && s.policies.count { it.scope=="global" }==1)
  s.policies.forEach { require((it.scope=="global" || loans.containsKey(it.scope)) && it.hour in 0..23 && it.minute in 0..59 && it.offset in 0..1 && it.intervalHours in setOf(3,12,24)) }
  s.installments.fold(0L) { a,i -> Math.addExact(a,s.amount(i)) }
 }
}
