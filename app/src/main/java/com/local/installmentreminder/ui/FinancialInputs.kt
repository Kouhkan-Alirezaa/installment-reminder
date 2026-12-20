package com.local.installmentreminder.ui

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.input.*
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.local.installmentreminder.domain.*
import java.time.LocalDate

/** Formatting is visual only, with an explicit mapping so mid-number edits retain their cursor. */
private object ThousandsTransformation:VisualTransformation {
 override fun filter(text:AnnotatedString):TransformedText {
  val raw=text.text
  val formatted=fa(raw.reversed().chunked(3).joinToString("٬").reversed())
  val originalToVisual=IntArray(raw.length+1)
  val visualToOriginal=IntArray(formatted.length+1)
  var count=0
  formatted.forEachIndexed { index,c ->
   if(c!='٬') { count++;originalToVisual[count]=index+1 }
   visualToOriginal[index+1]=count
  }
  return TransformedText(AnnotatedString(formatted),object:OffsetMapping {
   override fun originalToTransformed(offset:Int)=originalToVisual[offset.coerceIn(0,raw.length)]
   override fun transformedToOriginal(offset:Int)=visualToOriginal[offset.coerceIn(0,formatted.length)]
  })
 }
}
@Composable fun MoneyField(label:String,value:String,onChange:(String)->Unit) {
 OutlinedTextField(value=value,onValueChange={ new ->
  val normalized=digits(new).replace(",","").replace("٬","").trim()
  if(normalized.length<=19 && normalized.all { it in '0'..'9' })onChange(normalized)
 },label={Text(label)},modifier=Modifier.fillMaxWidth(),singleLine=true,
 keyboardOptions=KeyboardOptions(keyboardType=KeyboardType.Number),visualTransformation=ThousandsTransformation,
 supportingText={Text("مبلغ به تومان؛ با جداکننده هزارگان")})
}
private val months=listOf("فروردین","اردیبهشت","خرداد","تیر","مرداد","شهریور","مهر","آبان","آذر","دی","بهمن","اسفند")
@Composable fun PersianDatePicker(initial:PersianDate?,onDismiss:()->Unit,onSelect:(PersianDate)->Unit) {
 val today=remember { PersianCalendar.fromEpoch(LocalDate.now(IRAN).toEpochDay()) }
 val seed=initial?:today
 var year by rememberSaveable { mutableIntStateOf(seed.year) }
 var month by rememberSaveable { mutableIntStateOf(seed.month) }
 var chosen by remember { mutableStateOf(seed) }
 var chooseYear by remember { mutableStateOf(false) }
 var chooseMonth by remember { mutableStateOf(false) }
 fun move(delta:Int) { val n=year*12+month-1+delta;if(n in 1200*12..1600*12+11){year=n/12;month=n%12+1} }
 AlertDialog(onDismissRequest=onDismiss,title={Text("تاریخ اولین قسط")},text={
  Column(Modifier.heightIn(max=440.dp).verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(8.dp)) {
   Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.SpaceBetween) {
    TextButton({move(-1)},enabled=year>1200 || month>1,contentPadding=PaddingValues(0.dp),modifier=Modifier.width(36.dp)){Text("‹")}
    Box { TextButton({chooseMonth=true}){Text(months[month-1])};DropdownMenu(chooseMonth,{chooseMonth=false}) {months.forEachIndexed { index,name -> DropdownMenuItem(text={Text(name)},onClick={month=index+1;chooseMonth=false})}} }
    TextButton({chooseYear=true}){Text(fa(year))}
    TextButton({move(1)},enabled=year<1600 || month<12,contentPadding=PaddingValues(0.dp),modifier=Modifier.width(36.dp)){Text("›")}
   }
   Row {listOf("ش","ی","د","س","چ","پ","ج").forEach {name->Text(name,Modifier.weight(1f),textAlign=TextAlign.Center,color=MaterialTheme.colorScheme.onSurfaceVariant)} }
   val offset=(LocalDate.ofEpochDay(PersianCalendar.toEpoch(PersianDate(year,month,1))).dayOfWeek.value+1)%7
   val days=PersianCalendar.daysInMonth(year,month)
   for(week in 0 until (offset+days+6)/7) {
    Row(Modifier.fillMaxWidth()) {
     for(column in 0..6) {
      val day=week*7+column-offset+1
      if(day !in 1..days)Spacer(Modifier.weight(1f).height(40.dp)) else {
       val date=PersianDate(year,month,day);val selected=date==chosen
       Box(Modifier.weight(1f).height(40.dp).background(if(selected)MaterialTheme.colorScheme.primary else androidx.compose.ui.graphics.Color.Transparent,CircleShape).clickable{chosen=date},contentAlignment=Alignment.Center) {
        Text(fa(day),color=if(selected)MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface)
       }
      }
     }
    }
   }
   HorizontalDivider()
   Text("انتخاب: ${fa(chosen)}",style=MaterialTheme.typography.titleMedium)
   TextButton({chosen=today;year=today.year;month=today.month}){Text("امروز")}
  }
 },confirmButton={TextButton({onSelect(chosen)}){Text("انتخاب تاریخ")}},dismissButton={TextButton(onDismiss){Text("انصراف")}})
 if(chooseYear)AlertDialog(onDismissRequest={chooseYear=false},title={Text("انتخاب سال")},text={
  LazyColumn(Modifier.height(320.dp),state=rememberLazyListState((year-1200).coerceIn(0,400))) {
   items((1200..1600).toList()) { y -> TextButton({year=y;chooseYear=false},Modifier.fillMaxWidth()){Text(fa(y))} }
  }
 },confirmButton={TextButton({chooseYear=false}){Text("بستن")}})
}
