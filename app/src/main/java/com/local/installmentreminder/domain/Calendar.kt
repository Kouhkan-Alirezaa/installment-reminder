package com.local.installmentreminder.domain

import java.time.LocalDate

data class PersianDate(val year: Int, val month: Int, val day: Int) {
 override fun toString() = "%04d/%02d/%02d".format(java.util.Locale.US, year, month, day)
}
/** Jalaali break-year algorithm; integer Gregorian/Jalali JDN conversion.
 * Range intentionally restricted to 1200..1600 for application input. */
object PersianCalendar {
 private val breaks = intArrayOf(-61,9,38,199,426,686,756,818,1111,1181,1210,1635,2060,2097,2192,2262,2324,2394,2456,3178)
 private data class Cal(val leap:Int,val gy:Int,val march:Int)
 private fun cal(y:Int): Cal {
  require(y in -61..3177)
  val gy=y+621; var leapJ=-14; var jp=breaks[0]; var jump=0
  for (jm in breaks.drop(1)) { jump=jm-jp; if(y<jm) break; leapJ += (jump/33)*8+(jump%33)/4; jp=jm }
  var n=y-jp; leapJ += (n/33)*8+((n%33)+3)/4
  if(jump%33==4 && jump-n==4) leapJ++
  val leapG=gy/4-((gy/100+1)*3)/4-150
  val march=20+leapJ-leapG
  if(jump-n<6) n=n-jump+((jump+4)/33)*33
  var leap=((n+1)%33-1)%4; if(leap == -1) leap=4
  return Cal(leap,gy,march)
 }
 fun daysInMonth(y:Int,m:Int):Int { require(m in 1..12); return if(m<=6)31 else if(m<=11)30 else if(cal(y).leap==0)30 else 29 }
 fun toEpoch(d:PersianDate):Long {
  require(d.year in 1200..1600 && d.month in 1..12 && d.day in 1..daysInMonth(d.year,d.month)) { "تاریخ شمسی معتبر در بازه ۱۲۰۰ تا ۱۶۰۰ وارد کنید" }
  val c=cal(d.year)
  return LocalDate.of(c.gy,3,c.march).toEpochDay() + (d.month-1)*31L - (d.month/7)*(d.month-7L) + d.day-1
 }
 fun fromEpoch(epoch:Long):PersianDate {
  val g=LocalDate.ofEpochDay(epoch); var y=g.year-621; var c=cal(y)
  if(epoch < LocalDate.of(c.gy,3,c.march).toEpochDay()) { y--; c=cal(y) }
  val n=(epoch-LocalDate.of(c.gy,3,c.march).toEpochDay()).toInt()
  return if(n<186) PersianDate(y,n/31+1,n%31+1) else PersianDate(y,(n-186)/30+7,(n-186)%30+1)
 }
 fun monthly(first:PersianDate,index:Int,anchor:Int=first.day):Long {
  val m=first.year*12+first.month-1+index
  return toEpoch(PersianDate(m/12,m%12+1,minOf(anchor,daysInMonth(m/12,m%12+1))))
 }
 fun changeDay(epoch:Long,day:Int):Long { require(day in 1..31); val d=fromEpoch(epoch); return toEpoch(d.copy(day=minOf(day,daysInMonth(d.year,d.month)))) }
 fun parse(s:String):PersianDate {
  val p=digits(s).split('/','-'); require(p.size==3) { "تاریخ به شکل ۱۴۰۵/۰۸/۰۱ وارد شود" }
  return PersianDate(p[0].toInt(),p[1].toInt(),p[2].toInt()).also { toEpoch(it) }
 }
}
fun digits(s:String):String = buildString { s.forEach { c -> append(when(c) { in '۰'..'۹' -> '0'+(c-'۰'); in '٠'..'٩' -> '0'+(c-'٠'); else -> c }) } }
fun integer(s:String):Long {
 val t=digits(s).replace(",","").replace("٬","").trim()
 require(t.isNotEmpty() && t.all { it in '0'..'9' }) { "فقط عدد صحیح وارد کنید" }
 return t.toLongOrNull() ?: error("عدد بیش از حد بزرگ است")
}
fun fa(s:Any):String = s.toString().map { if(it in '0'..'9') '۰'+(it-'0') else it }.joinToString("")
fun money(n:Long):String = fa(java.text.NumberFormat.getIntegerInstance(java.util.Locale.US).format(n))
