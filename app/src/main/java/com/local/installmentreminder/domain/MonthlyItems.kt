package com.local.installmentreminder.domain

enum class MonthSection(val label:String,val title:String,val emptyMessage:String) {
 ALL("همه","همه اقساط این ماه","برای این ماه قسطی ثبت نشده است"),
 PAID("پرداخت‌شده","اقساط پرداخت‌شده این ماه","قسط پرداخت‌شده‌ای در این ماه وجود ندارد"),
 REMAINING("باقی‌مانده","اقساط باقی‌مانده این ماه","قسط پرداخت‌نشده‌ای در این ماه باقی نمانده است")
}
/** Shared by dashboard totals and drill-down lists so their membership stays identical. */
fun Snapshot.monthlyItems(today:Long,section:MonthSection=MonthSection.ALL):List<Installment> {
 val current=PersianCalendar.fromEpoch(today)
 return installments.filter { i ->
  val due=PersianCalendar.fromEpoch(i.due)
  due.year==current.year && due.month==current.month && when(section) {
   MonthSection.ALL->true;MonthSection.PAID->i.paid;MonthSection.REMAINING->!i.paid
  }
 }.sortedWith(compareBy<Installment>{it.due}.thenBy{it.sequence}.thenBy{it.id})
}
