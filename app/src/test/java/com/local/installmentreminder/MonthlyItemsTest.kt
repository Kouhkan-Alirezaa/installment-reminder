package com.local.installmentreminder

import com.local.installmentreminder.domain.*
import org.junit.Test
import org.junit.Assert.*

class MonthlyItemsTest {
 private val today=PersianCalendar.toEpoch(PersianDate(1405,8,10))
 private fun data():Snapshot {
  val(l,i)=Rules.create(Draft("وام",1000,4,PersianDate(1405,7,20),0),1000)
  return Snapshot(listOf(l),i)
 }
 @Test fun onlyCurrentDueMonth() {val s=data();val rows=s.monthlyItems(today);assertEquals(listOf(2),rows.map{it.sequence});assertEquals(PersianDate(1405,8,20),PersianCalendar.fromEpoch(rows[0].due))}
 @Test fun paidAndRemainingPartitionDashboard() {val a=data();val s=a.copy(installments=a.installments.map{if(it.sequence==2)it.copy(paid=true,source="MANUAL",paidAt=1000) else it});val all=s.monthlyItems(today);val paid=s.monthlyItems(today,MonthSection.PAID);val remaining=s.monthlyItems(today,MonthSection.REMAINING);assertEquals(all,paid);assertTrue(remaining.isEmpty());assertEquals(all.size,paid.size+remaining.size)}
 @Test fun paymentMovesToPaidList() {val s=data();val item=s.monthlyItems(today).single();assertEquals(listOf(item),s.monthlyItems(today,MonthSection.REMAINING));val changed=s.copy(installments=s.installments.map{if(it.id==item.id)it.copy(paid=true,paidAt=1000,source="MANUAL") else it});assertEquals(1,changed.monthlyItems(today,MonthSection.PAID).size);assertTrue(changed.monthlyItems(today,MonthSection.REMAINING).isEmpty())}
 @Test fun paidOverridesIncludedInTotals() {val a=data();val paid=a.copy(installments=a.installments.map{if(it.sequence==2)it.copy(paid=true,source="MANUAL",paidAt=1000) else it});val s=Rules.changeAmount(paid,a.loans[0].id,3000,2000);assertEquals(1000L,s.amount(s.monthlyItems(today,MonthSection.PAID).single()))}
 @Test fun noOtherYearWithSameMonth() {val s=data();assertTrue(s.monthlyItems(PersianCalendar.toEpoch(PersianDate(1406,8,1))).isEmpty())}
}
