package com.local.installmentreminder

import com.local.installmentreminder.domain.*
import com.local.installmentreminder.data.BackupCodec
import org.junit.Test
import org.junit.Assert.*
import org.json.JSONObject
import java.time.*

class Revision13Test {
 private val day=LocalDate.of(2026,10,22).toEpochDay()
 private fun now(h:Int,m:Int=0)=LocalDate.ofEpochDay(day).atTime(h,m).atZone(IRAN).toInstant()
 private fun sample(interval:Int=24,first:Long=day,initial:Int=0):Snapshot {
  val(l,i)=Rules.create(Draft("وام",1000,3,PersianCalendar.fromEpoch(first),initial),1000)
  return Snapshot(listOf(l),i,listOf(Policy(hour=9,intervalHours=interval)))
 }
 @Test fun firstDayThreeHoursNeverBeforeAnchor() {val s=sample(3);assertEquals(setOf(540,720,900,1080,1260),Rules.groups(s,day).keys);assertTrue(Rules.currentGroups(s,day,539).isEmpty())}
 @Test fun afterFirstDayIncludesOvernight() {val s=sample(3,day-1);assertEquals(8,Rules.groups(s,day).size);assertEquals(setOf(0),Rules.currentGroups(s,day,60).keys)}
 @Test fun twelveHours() {assertEquals(setOf(540,1260),Rules.groups(sample(12),day).keys)}
 @Test fun dailyRemainsOneSlot() {assertEquals(setOf(540),Rules.groups(sample(),day).keys)}
 @Test fun latestSlotOnlyAfterMissedHours() {val s=sample(3,day-1);val groups=Rules.currentGroups(s,day,1000);assertEquals(setOf(900),groups.keys);assertEquals(1,groups[900]!!.size)}
 @Test fun nextStartsAtAnchor() {val events=Rules.next(sample(3),now(8));assertEquals(now(9),events.values.minOrNull());assertTrue(events.values.all { !it.isBefore(now(9)) })}
 @Test fun twelveHourBoundaryNextDay() {val events=Rules.next(sample(12),now(22));assertEquals(now(9).plusSeconds(86400),events.values.minOrNull())}
 @Test fun offsetStartsPreviousDay() {val s=sample(3,day+1);val changed=s.copy(policies=listOf(Policy(hour=9,offset=1,intervalHours=3)));assertEquals(5,Rules.groups(changed,day).size)}
 @Test fun paidStopsAllIntervals() {val s=sample(3).let { it.copy(installments=it.installments.map { i->i.copy(paid=true,source="MANUAL",paidAt=1000) }) };assertTrue(Rules.groups(s,day+100).isEmpty());assertTrue(Rules.next(s,now(10)).isEmpty())}
 @Test fun amountEditPreservesPaidAmounts() {val s=sample(initial=1);val next=Rules.changeAmount(s,s.loans[0].id,2500,2000);assertEquals(1000L,next.amount(next.installments[0]));assertEquals(2500L,next.amount(next.installments[1]));assertEquals(5000L,next.remaining());assertEquals(s.installments[0].paidAt,next.installments[0].paidAt)}
 @Test fun repeatedEditStillPreservesOriginalPaid() {val s=sample(initial=1);val a=Rules.changeAmount(s,s.loans[0].id,2000,2000);val b=Rules.changeAmount(a,s.loans[0].id,3000,3000);assertEquals(1000L,b.amount(b.installments[0]));assertEquals(6000L,b.remaining())}
 @Test(expected=IllegalArgumentException::class) fun invalidAmountRejected() {val s=sample();Rules.changeAmount(s,s.loans[0].id,0,2000)}
 @Test fun backupKeepsIntervalAndPaidAmount() {val s=sample(3,initial=1);val changed=Rules.changeAmount(s,s.loans[0].id,2500,2000);assertEquals(changed,BackupCodec.decode(BackupCodec.encode(changed,Instant.EPOCH)))}
 @Test fun oldBackupDefaultsToDaily() {
  val s=sample();val j=JSONObject(BackupCodec.encode(s,Instant.EPOCH));j.put("formatVersion",1);val d=j.getJSONObject("data")
  d.getJSONArray("policies").getJSONObject(0).remove("intervalHours")
  val rows=d.getJSONArray("installments");for(i in 0 until rows.length())rows.getJSONObject(i).remove("amountOverrideToman")
  assertEquals(s,BackupCodec.decode(j.toString()))
 }
 @Test fun intervalGroupingAcrossLoans() {val a=sample(3);val b=sample(12);val s=Snapshot(a.loans+b.loans,a.installments+b.installments,listOf(Policy(),Policy(a.loans[0].id,9,0,0,3),Policy(b.loans[0].id,9,0,0,12)));assertEquals(2,Rules.currentGroups(s,day,550)[540]!!.size);assertEquals(setOf(540,720),Rules.currentGroups(s,day,730).keys)}
}
