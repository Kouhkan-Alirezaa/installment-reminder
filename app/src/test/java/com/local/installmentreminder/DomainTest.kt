package com.local.installmentreminder

import com.local.installmentreminder.domain.*
import com.local.installmentreminder.data.BackupCodec
import org.junit.Test
import org.junit.Assert.*
import java.time.*

class DomainTest {
 private fun sample(k:Int=0):Snapshot { val(l,i)=Rules.create(Draft("وام نمونه",1000000,12,PersianDate(1403,11,30),k),1000);return Snapshot(listOf(l),i) }
 @Test fun knownNowruz() { assertEquals(LocalDate.of(2024,3,20).toEpochDay(),PersianCalendar.toEpoch(PersianDate(1403,1,1))); assertEquals(LocalDate.of(2025,3,21).toEpochDay(),PersianCalendar.toEpoch(PersianDate(1404,1,1))) }
 @Test fun exhaustiveRoundTrip() { for(y in 1300..1500) for(m in 1..12) for(d in 1..PersianCalendar.daysInMonth(y,m)) {val p=PersianDate(y,m,d);assertEquals(p,PersianCalendar.fromEpoch(PersianCalendar.toEpoch(p)))} }
 @Test fun anchorRetained() { val f=PersianDate(1403,6,31);assertEquals(PersianDate(1403,7,30),PersianCalendar.fromEpoch(PersianCalendar.monthly(f,1)));assertEquals(PersianDate(1404,1,31),PersianCalendar.fromEpoch(PersianCalendar.monthly(f,7))) }
 @Test fun esfandLeap() {assertEquals(30,PersianCalendar.daysInMonth(1403,12));assertEquals(29,PersianCalendar.daysInMonth(1404,12))}
 @Test fun previousNowruz() {assertEquals(PersianDate(1403,12,30),PersianCalendar.fromEpoch(PersianCalendar.toEpoch(PersianDate(1404,1,1))-1))}
 @Test fun initialPayment() {val s=sample(3);assertEquals(12,s.installments.size);assertEquals(3,s.installments.count{it.paid});assertTrue(s.installments.take(3).all{it.paidAt==null && it.source=="IMPORTED_INITIAL"});assertEquals(9000000L,s.remaining());Rules.validate(s)}
 @Test fun fullyPaidNoReminder() {val s=sample(12);assertTrue(Rules.groups(s,Long.MAX_VALUE-10).isEmpty());assertTrue(Rules.next(s,Instant.now()).isEmpty())}
 @Test fun initialNone() {assertEquals(12000000L,sample().remaining())}
 @Test(expected=IllegalArgumentException::class) fun zeroAmount() {Rules.create(Draft("x",0,1,PersianDate(1405,1,1),0),0)}
 @Test(expected=IllegalArgumentException::class) fun initialTooMany() {Rules.create(Draft("x",1,1,PersianDate(1405,1,1),2),0)}
 @Test(expected=ArithmeticException::class) fun overflow() {Rules.create(Draft("x",Long.MAX_VALUE,2,PersianDate(1405,1,1),0),0)}
 @Test fun digitFormats() {assertEquals(1234567L,integer("۱٬۲۳۴٬۵۶۷"));assertEquals(123L,integer("١٢٣"));assertEquals(PersianDate(1405,8,1),PersianCalendar.parse("۱۴۰۵/۰۸/۰۱"))}
 @Test(expected=IllegalArgumentException::class) fun decimalRejected() {integer("1.5")}
 @Test fun changePreservesPaidAndMonths() {val s=sample(3);val paidFuture=s.installments[6].copy(paid=true,paidAt=1,source="MANUAL");val rows=s.installments.map{if(it.id==paidFuture.id)paidFuture else it};val next=Rules.change(rows,s.loans[0].id,4,31);assertEquals(rows.take(3),next.take(3));assertEquals(paidFuture,next[6]);rows.zip(next).forEach{(a,b)->assertEquals(PersianCalendar.fromEpoch(a.due).month,PersianCalendar.fromEpoch(b.due).month)}}
 @Test fun offsetAndGroups() {val a=sample();val b=sample();val s=Snapshot(a.loans+b.loans,a.installments+b.installments,listOf(Policy(),Policy(b.loans[0].id,18,0,1)));val day=a.installments.first().due;assertEquals(1,Rules.groups(s,day-1).size);assertEquals(setOf(540,1080),Rules.groups(s,day).keys)}
 @Test fun overdueEachCountedOnce() {val s=sample();val day=s.installments.last().due+1;assertEquals(12,Rules.groups(s,day)[540]!!.size)}
 @Test fun nextIsFuture() {val s=sample();val now=Instant.parse("2026-10-22T08:00:00Z");assertTrue(Rules.next(s,now).values.all{it.isAfter(now)});assertEquals(9,Rules.next(s,now)[540]!!.atZone(IRAN).hour)}
 @Test fun backupRoundTrip() {val s=sample(3);assertEquals(s,BackupCodec.decode(BackupCodec.encode(s,Instant.EPOCH)))}
 @Test(expected=IllegalArgumentException::class) fun duplicateRejected() {val s=sample();Rules.validate(s.copy(loans=s.loans+s.loans))}
 @Test(expected=IllegalArgumentException::class) fun missingChildrenRejected() {val s=sample();Rules.validate(s.copy(installments=s.installments.drop(1)))}
 @Test(expected=IllegalArgumentException::class) fun wrongPaymentRejected() {val s=sample();Rules.validate(s.copy(installments=s.installments.map{it.copy(paid=true)}))}
 @Test(expected=IllegalArgumentException::class) fun wrongVersionRejected() {val text=BackupCodec.encode(sample(),Instant.EPOCH).replace("\"formatVersion\": 2","\"formatVersion\": 99");BackupCodec.decode(text)}
 @Test(expected=IllegalArgumentException::class) fun wrongNumberTypeRejected() {val text=BackupCodec.encode(sample(),Instant.EPOCH).replace("\"amountToman\": 1000000","\"amountToman\": \"1000000\"");BackupCodec.decode(text)}
 @Test fun maxInstallments() {val(l,i)=Rules.create(Draft("طولانی",1,1200,PersianDate(1405,1,31),0),0);assertEquals(1200,i.size);Rules.validate(Snapshot(listOf(l),i))}
}
