package com.local.installmentreminder.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.local.installmentreminder.domain.*

@Composable fun LoanForm(global:Policy,busy:Boolean,onCancel:()->Unit,onSave:(Draft)->Unit) {
 var title by rememberSaveable { mutableStateOf("") };var amount by rememberSaveable {mutableStateOf("")};var count by rememberSaveable {mutableStateOf("")}
 var first by rememberSaveable {mutableStateOf("")};var paid by rememberSaveable {mutableStateOf("۰")}
 var calendar by remember {mutableStateOf(false)}
 var interval by rememberSaveable {mutableIntStateOf(global.intervalHours)}
 var custom by rememberSaveable {mutableStateOf(false)};var hour by rememberSaveable {mutableIntStateOf(global.hour)};var minute by rememberSaveable {mutableIntStateOf(global.minute)};var offset by rememberSaveable {mutableIntStateOf(global.offset)}
 var preview by remember {mutableStateOf<Draft?>(null)};var error by remember {mutableStateOf<String?>(null)};var discard by remember {mutableStateOf(false)}
 val dirty=title.isNotBlank() || amount.isNotBlank() || count.isNotBlank() || first.isNotBlank() || paid!="۰" || custom
 fun leave() {if(dirty)discard=true else onCancel()}
 BackHandler {leave()}
 PageColumn {
  Text("مشخصات وام",style=MaterialTheme.typography.headlineSmall)
  Field("عنوان وام یا اعتبار",title,{title=it});MoneyField("مبلغ هر قسط · تومان",amount,{amount=it})
  Field("تعداد کل اقساط (۱ تا ۱۲۰۰)",count,{count=it},true)
  OutlinedButton({calendar=true},Modifier.fillMaxWidth().heightIn(min=56.dp)) {Text(if(first.isBlank())"انتخاب تاریخ اولین قسط از تقویم شمسی" else "تاریخ اولین قسط: ${fa(first)}") }
  Text("تاریخ شمسی است؛ روز ۳۱ در ماه کوتاه‌تر، آخرین روز همان ماه می‌شود.",style=MaterialTheme.typography.bodySmall)
  Field("تعداد اقساط قبلاً پرداخت‌شده",paid,{paid=it},true)
  Row { Checkbox(custom,{custom=it});Text("یادآوری اختصاصی این وام",Modifier.padding(top=12.dp)) }
  if(custom)PolicyEditor(Policy(hour=hour,minute=minute,offset=offset,intervalHours=interval)){hour=it.hour;minute=it.minute;offset=it.offset;interval=it.intervalHours}
  else Text("پیروی از تنظیم عمومی: ساعت ${fa("%02d:%02d".format(global.hour,global.minute))} به وقت ایران")
  if(error!=null)Text(error!!,color=MaterialTheme.colorScheme.error)
  Action("پیش‌نمایش و ذخیره",!busy) {
   try {
    val n=integer(count);val k=integer(paid);require(n in 1..1200 && k in 0..n){"تعداد کل یا پرداخت‌شده نامعتبر است"}
    val draft=Draft(title,integer(amount),n.toInt(),PersianCalendar.parse(first),k.toInt(),if(custom)Policy(hour=hour,minute=minute,offset=offset,intervalHours=interval) else null)
    Rules.create(draft,0);error=null;preview=draft
   }catch(e:Exception){error=e.message?:"اطلاعات را بررسی کنید"}
  }
  TextButton({leave()},Modifier.fillMaxWidth()){Text("انصراف")}
 }
 if(calendar)PersianDatePicker(first.takeIf { it.isNotBlank() }?.let { PersianCalendar.parse(it) },{calendar=false}) {first=it.toString();calendar=false}
 if(preview!=null) {
  val d=preview!!;val(_,rows)=Rules.create(d,0)
  Confirm("پیش‌نمایش وام","${d.title}\n${fa(d.count)} قسط؛ ${fa(d.initialPaid)} پرداخت‌شده\nمانده: ${money(Math.multiplyExact(d.amount,(d.count-d.initialPaid).toLong()))} تومان\n${rows.firstOrNull{!it.paid}?.let{"نزدیک‌ترین قسط: ${fa(PersianCalendar.fromEpoch(it.due))}"} ?: "وام تسویه‌شده است"}","ذخیره وام",{preview=null}){preview=null;onSave(d)}
 }
 if(discard)Confirm("تغییرات ذخیره نشده‌اند","از فرم خارج می‌شوید؟","خروج",{discard=false}){discard=false;onCancel()}
}

@Composable fun LoanDetail(loan:Loan,s:Snapshot,today:Long,busy:Boolean,vm:AppViewModel,onUndo:(Installment)->Unit,onDeleted:()->Unit) {
 var delete by remember {mutableStateOf(false)};var rename by remember {mutableStateOf(false)};var name by remember(loan.title){mutableStateOf(loan.title)}
 var amountDialog by remember {mutableStateOf(false)}
 var change by remember {mutableStateOf(false)};var policyDialog by remember {mutableStateOf(false)}
 val rows=s.installments.filter{it.loanId==loan.id}.sortedBy{it.sequence}
 LazyColumn(Modifier.fillMaxSize(),contentPadding=PaddingValues(16.dp),verticalArrangement=Arrangement.spacedBy(12.dp)) {
  item { Text(loan.title,style=MaterialTheme.typography.headlineMedium);Text("مانده: ${money(s.remaining(loan.id))} تومان",style=MaterialTheme.typography.titleLarge);Text("${fa(rows.count{it.paid})} از ${fa(loan.count)} قسط پرداخت شده") }
  item { val p=s.policy(loan.id);Text("یادآوری ${if(s.policies.any{it.scope==loan.id})"اختصاصی" else "عمومی"} · ${fa("%02d:%02d".format(p.hour,p.minute))} به وقت ایران · ${if(p.offset==1)"از یک روز قبل" else "از سررسید"} · ${if(p.intervalHours==24)"روزانه" else "هر ${fa(p.intervalHours)} ساعت"}") }
  item { Column {
   OutlinedButton({rename=true},Modifier.fillMaxWidth(),enabled=!busy){Text("ویرایش عنوان")}
   OutlinedButton({amountDialog=true},Modifier.fillMaxWidth(),enabled=!busy && rows.any{!it.paid}){Text("اصلاح مبلغ اقساط")}
   OutlinedButton({policyDialog=true},Modifier.fillMaxWidth(),enabled=!busy){Text("تنظیم یادآوری این وام")}
   OutlinedButton({change=true},Modifier.fillMaxWidth(),enabled=!busy && rows.any{!it.paid}){Text("تغییر روز سررسید")}
   TextButton({delete=true},Modifier.fillMaxWidth(),enabled=!busy){Text("حذف وام",color=MaterialTheme.colorScheme.error)}
  } }
  items(rows,key={it.id}) { i->InstallmentCard(i,loan,today,busy,{if(i.paid)onUndo(i) else vm.perform{vm.app.repo.paid(i.id,true)}},{}) }
 }
 if(delete)Confirm("حذف ${loan.title}","این وام و ${fa(loan.count)} قسط آن، شامل ${fa(rows.count{it.paid})} پرداخت ثبت‌شده، حذف می‌شوند. این حذف قابل بازگردانی نیست.","حذف وام و اقساط",{delete=false}){delete=false;vm.perform{vm.app.repo.delete(loan.id);kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Main){onDeleted()}}}
 if(amountDialog) {
  var value by remember {mutableStateOf(loan.amount.toString())};var issue by remember {mutableStateOf<String?>(null)}
  AlertDialog(onDismissRequest={amountDialog=false},title={Text("اصلاح مبلغ قسط")},text={Column(verticalArrangement=Arrangement.spacedBy(8.dp)) {
   MoneyField("مبلغ جدید · تومان",value,{value=it})
   Text("مبلغ ${fa(rows.count{!it.paid})} قسط پرداخت‌نشده تغییر می‌کند. مبالغ اقساط پرداخت‌شده حفظ می‌شوند.")
   if(issue!=null)Text(issue!!,color=MaterialTheme.colorScheme.error)
  }},confirmButton={TextButton({try {
   val n=integer(value);Rules.changeAmount(s,loan.id,n,vm.app.repo.clock.millis());amountDialog=false;vm.perform{vm.app.repo.amount(loan.id,n)}
  }catch(_:Exception){issue="مبلغ مثبت و در محدوده مجاز وارد کنید"}}){Text("اعمال مبلغ")}},dismissButton={TextButton({amountDialog=false}){Text("انصراف")}})
 }
 if(rename)AlertDialog(onDismissRequest={rename=false},title={Text("ویرایش عنوان")},text={Field("عنوان",name,{name=it})},confirmButton={TextButton({if(name.trim().length in 1..80){rename=false;vm.perform{vm.app.repo.rename(loan.id,name)}}},enabled=name.trim().length in 1..80){Text("ذخیره")}},dismissButton={TextButton({rename=false}){Text("انصراف")}})
 if(policyDialog) {
  var custom by remember {mutableStateOf(s.policies.any{it.scope==loan.id})};var p by remember {mutableStateOf(s.policy(loan.id))}
  AlertDialog(onDismissRequest={policyDialog=false},title={Text("یادآوری وام")},text={Column(Modifier.heightIn(max=380.dp).verticalScroll(rememberScrollState())) {Row{Checkbox(custom,{custom=it});Text("تنظیم اختصاصی",Modifier.padding(top=12.dp))};if(custom)PolicyEditor(p){p=it}else Text("از تنظیم عمومی پیروی می‌کند")}},confirmButton={TextButton({policyDialog=false;vm.perform{vm.app.repo.policy(loan.id,if(custom)p else null)}}){Text("ذخیره")}},dismissButton={TextButton({policyDialog=false}){Text("انصراف")}})
 }
 if(change) {
  var start by remember {mutableStateOf(rows.first{!it.paid}.sequence.toString())};var day by remember{mutableStateOf(loan.anchor.toString())};var preview by remember{mutableStateOf<List<Installment>?>(null)};var error by remember{mutableStateOf<String?>(null)}
  if(preview==null)AlertDialog(onDismissRequest={change=false},title={Text("تغییر روز سررسید")},text={Column(verticalArrangement=Arrangement.spacedBy(8.dp)) {
   Text("ماه اقساط حفظ می‌شود. فقط اقساط پرداخت‌نشده از شماره منتخب تغییر می‌کنند.")
   Field("شماره قسط شروع",start,{start=it},true);Field("روز جدید (۱ تا ۳۱)",day,{day=it},true)
   if(error!=null)Text(error!!,color=MaterialTheme.colorScheme.error)
  }},confirmButton={TextButton({try {val n=integer(start);val d=integer(day);require(n in 1..loan.count && d in 1..31);preview=Rules.change(rows,loan.id,n.toInt(),d.toInt())}catch(_:Exception){error="شماره یک قسط پرداخت‌نشده و روز ۱ تا ۳۱ را وارد کنید"}}){Text("پیش‌نمایش")}},dismissButton={TextButton({change=false}){Text("انصراف")}})
  else {
   val changed=preview!!.filterIndexed { index,i->i!=rows[index] }
   AlertDialog(onDismissRequest={preview=null},title={Text("پیش‌نمایش تغییر")},text={LazyColumn {item{Text("${fa(changed.size)} قسط تغییر می‌کند؛ سوابق پرداخت حفظ می‌شوند.")};if(changed.any{it.due<today})item{Text("این تغییر قسط را عقب‌افتاده می‌کند؛ یادآوری جبرانی ممکن است ارسال شود.",color=MaterialTheme.colorScheme.error)};items(changed){i->Text("قسط ${fa(i.sequence)}: ${fa(PersianCalendar.fromEpoch(rows.first{it.id==i.id}.due))} ← ${fa(PersianCalendar.fromEpoch(i.due))}",Modifier.padding(vertical=4.dp))}}},confirmButton={TextButton({change=false;vm.perform{vm.app.repo.changeDay(loan.id,integer(start).toInt(),integer(day).toInt())}}){Text("اعمال تغییر")}},dismissButton={TextButton({preview=null}){Text("بازگشت")}})
  }
 }
}
