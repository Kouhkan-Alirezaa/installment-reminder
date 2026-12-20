package com.local.installmentreminder.ui

import android.Manifest
import android.app.TimePickerDialog
import android.content.Intent
import android.os.Build
import android.provider.Settings as AndroidSettings
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.Alignment
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.local.installmentreminder.domain.*
import kotlinx.coroutines.flow.MutableStateFlow
import java.time.*

@Composable fun Field(label:String,value:String,onChange:(String)->Unit,numeric:Boolean=false) {
 OutlinedTextField(value,onChange,label={Text(label)},modifier=Modifier.fillMaxWidth(),singleLine=true,keyboardOptions=KeyboardOptions(keyboardType=if(numeric)KeyboardType.Number else KeyboardType.Text))
}
@Composable fun PageColumn(content:@Composable ColumnScope.()->Unit) { Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),verticalArrangement=Arrangement.spacedBy(12.dp),content=content) }
@Composable fun Action(text:String,enabled:Boolean=true,onClick:()->Unit) { Button(onClick,Modifier.fillMaxWidth().heightIn(min=48.dp),enabled=enabled) { Text(text) } }
@Composable fun Confirm(title:String,text:String,yes:String="تأیید",onDismiss:()->Unit,onYes:()->Unit) { AlertDialog(onDismissRequest=onDismiss,title={Text(title)},text={Text(text)},confirmButton={TextButton(onYes){Text(yes)}},dismissButton={TextButton(onDismiss){Text("انصراف")}}) }
@Composable fun PolicyEditor(initial:Policy,onChange:(Policy)->Unit) {
 val ctx=LocalContext.current
 val pickerTheme=if(MaterialTheme.colorScheme.background.luminance()<0.5f)android.R.style.Theme_Material_Dialog_Alert else android.R.style.Theme_Material_Light_Dialog_Alert
 OutlinedButton(onClick={TimePickerDialog(ctx,pickerTheme,{_,h,m->onChange(initial.copy(hour=h,minute=m))},initial.hour,initial.minute,true).show()},Modifier.fillMaxWidth().heightIn(min=48.dp)) { Text("ساعت ${fa("%02d:%02d".format(initial.hour,initial.minute))} · به وقت ایران") }
 Row { FilterChip(initial.offset==0,{onChange(initial.copy(offset=0))},label={Text("روز سررسید")}); Spacer(Modifier.width(8.dp)); FilterChip(initial.offset==1,{onChange(initial.copy(offset=1))},label={Text("یک روز قبل")}) }
 Text("دوره تکرار تا زمان پرداخت",style=MaterialTheme.typography.labelLarge)
 Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(6.dp)) {
  listOf(24 to "روزانه",12 to "۱۲ ساعت",3 to "۳ ساعت").forEach { (hours,label) ->
   FilterChip(initial.intervalHours==hours,{onChange(initial.copy(intervalHours=hours))},label={Text(label,style=MaterialTheme.typography.labelSmall)},modifier=Modifier.weight(1f))
  }
 }
 Text(if(initial.intervalHours==24)"هر روز در ساعت انتخابی تا ثبت پرداخت" else "هر ${fa(initial.intervalHours)} ساعت از زمان شروع، شامل ساعات شب، تا ثبت پرداخت",style=MaterialTheme.typography.bodySmall)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable fun AppScreen(vm:AppViewModel,groupState:MutableStateFlow<Int?>) {
 val state by vm.snapshot.collectAsStateWithLifecycle(); val busy by vm.busy.collectAsStateWithLifecycle(); val error by vm.error.collectAsStateWithLifecycle()
 val group by groupState.collectAsStateWithLifecycle()
 var page by rememberSaveableCompat("home"); var selected by rememberSaveableCompat("")
 var monthFilter by rememberSaveableCompat("ALL")
 var detailBack by rememberSaveableCompat("loans")
 val ctx=LocalContext.current
 var undo by remember { mutableStateOf<Installment?>(null) }
 var initialPolicy by remember { mutableStateOf(Policy()) }
 var resumeTick by remember { mutableIntStateOf(0) }
 var today by remember { mutableLongStateOf(vm.app.repo.clock.instant().atZone(IRAN).toLocalDate().toEpochDay()) }
 LaunchedEffect(resumeTick) {
  while(true) {
   val now=vm.app.repo.clock.instant();val local=now.atZone(IRAN)
   today=local.toLocalDate().toEpochDay()
   val next=local.toLocalDate().plusDays(1).atStartOfDay(IRAN).toInstant()
   kotlinx.coroutines.delay(maxOf(1000,Duration.between(now,next).toMillis()))
  }
 }
 val lifecycle=androidx.lifecycle.compose.LocalLifecycleOwner.current
 DisposableEffect(lifecycle) { val obs=androidx.lifecycle.LifecycleEventObserver { _,e -> if(e==androidx.lifecycle.Lifecycle.Event.ON_RESUME)resumeTick++ }; lifecycle.lifecycle.addObserver(obs); onDispose { lifecycle.lifecycle.removeObserver(obs) } }
 val permission=rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { resumeTick++ }
 fun requestNotifications() { if(Build.VERSION.SDK_INT>=33)permission.launch(Manifest.permission.POST_NOTIFICATIONS) else ctx.startActivity(Intent(AndroidSettings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(AndroidSettings.EXTRA_APP_PACKAGE,ctx.packageName)) }
 LaunchedEffect(group) { if(group!=null)page="notification" }
 BackHandler(page!="home" && page!="form") { if(page=="detail")page=detailBack else {page="home"; groupState.value=null} }
 val s=state
 if(s==null) { Box(Modifier.fillMaxSize(),contentAlignment=androidx.compose.ui.Alignment.Center){CircularProgressIndicator()}; return }
 if(!s.settings.onboarded) {
  Surface(Modifier.safeDrawingPadding()) { PageColumn {
   Text("یادآور اقساط",style=MaterialTheme.typography.headlineMedium)
   Text("وام‌هایتان را ثبت کنید؛ زمان پرداخت را به یادآور بسپارید.")
   Text("کاملاً آفلاین، بدون حساب کاربری. ثبت «پرداخت شد» را خودتان انجام می‌دهید.")
   Text("یادآوری پیش‌فرض",style=MaterialTheme.typography.titleLarge)
   PolicyEditor(initialPolicy){initialPolicy=it}
   Action("فعال‌کردن اعلان‌ها") { requestNotifications() }
   Action("شروع",!busy) { vm.perform { vm.app.repo.policy("global",initialPolicy); vm.app.repo.onboard() } }
  }
 } } else Scaffold(
  topBar={TopAppBar(title={Text(when(page){"home"->"خانه";"loans"->"وام‌ها";"settings"->"تنظیمات";"form"->"افزودن وام";"notification"->"اقساط این یادآوری";"monthly"->MonthSection.valueOf(monthFilter).title;else->"جزئیات وام"})},navigationIcon={if(page !in listOf("home","loans","settings","form"))TextButton({val back=if(page=="detail")detailBack else "home";page=back;if(back!="notification")groupState.value=null}){Text("بازگشت")}})},
  bottomBar={if(page in listOf("home","loans","settings"))NavigationBar { listOf("home" to "خانه","loans" to "وام‌ها","settings" to "تنظیمات").forEach { (key,label)->NavigationBarItem(page==key,{page=key},icon={Text(when(key){"home"->"⌂";"loans"->"▤";else->"⚙"})},label={Text(label)}) } } }
 ) { padding -> Box(Modifier.padding(padding)) {
  when(page) {
   "home","notification" -> {
    val unpaid=s.installments.filterNot { it.paid }.sortedBy { it.due }
    val displayed=if(page=="notification")Rules.groups(s,today)[group].orEmpty().sortedBy { it.due } else unpaid.filter { it.due<=today+7 }
    val current=PersianCalendar.fromEpoch(today)
    val month=s.monthlyItems(today)
    fun sum(items:List<Installment>)=items.fold(0L){a,i->Math.addExact(a,s.amount(i))}
    LazyColumn(Modifier.fillMaxSize(),contentPadding=PaddingValues(16.dp),verticalArrangement=Arrangement.spacedBy(12.dp)) {
     item { Text(fa(current),style=MaterialTheme.typography.titleMedium) }
     if(page=="home") {
      item {
       Text("اقساط این ماه",style=MaterialTheme.typography.headlineSmall,fontWeight=FontWeight.Bold)
       Spacer(Modifier.height(12.dp))
       Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min),horizontalArrangement=Arrangement.spacedBy(8.dp)) {
        MonthlyDashboardCard("مجموع ماه",sum(month),month.size,MaterialTheme.colorScheme.primaryContainer,MaterialTheme.colorScheme.onPrimaryContainer,Modifier.weight(1f).fillMaxHeight(),onClick={monthFilter="ALL";page="monthly"})
        MonthlyDashboardCard("پرداخت‌شده",sum(month.filter { it.paid }),month.count { it.paid },MaterialTheme.colorScheme.secondaryContainer,MaterialTheme.colorScheme.onSecondaryContainer,Modifier.weight(1f).fillMaxHeight(),onClick={monthFilter="PAID";page="monthly"})
        MonthlyDashboardCard("باقی‌مانده",sum(month.filterNot { it.paid }),month.count { !it.paid },MaterialTheme.colorScheme.tertiaryContainer,MaterialTheme.colorScheme.onTertiaryContainer,Modifier.weight(1f).fillMaxHeight(),onClick={monthFilter="REMAINING";page="monthly"})
       }
       Spacer(Modifier.height(10.dp))
       Text("بر اساس سررسید اقساط در ماه شمسی جاری",style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onSurfaceVariant)
      }
      item { Text("معوقه ماه‌های قبل: ${money(sum(unpaid.filter { val d=PersianCalendar.fromEpoch(it.due); it.due<today && (d.year!=current.year || d.month!=current.month) }))} تومان") }
      item { OutlinedButton({page="form"},Modifier.fillMaxWidth()){Text("＋ افزودن وام") } }
     }
     if(s.loans.isEmpty())item { Text("هنوز وامی ثبت نکرده‌اید؛ اولین وام را اضافه کنید.") }
     if(displayed.isEmpty())item { Text(if(page=="notification")"همه موارد این یادآوری رسیدگی شده‌اند" else "برای امروز و هفت روز آینده قسط پرداخت‌نشده‌ای ندارید") }
     val sections=if(page=="notification") listOf("اقساط قابل پیگیری" to displayed) else listOf("عقب‌افتاده" to displayed.filter { it.due<today },"امروز" to displayed.filter { it.due==today },"هفت روز آینده" to displayed.filter { it.due>today })
     sections.forEach { (title,rows)-> if(rows.isNotEmpty()) { item { Text(title,style=MaterialTheme.typography.titleLarge) }; items(rows,key={it.id}) { i -> InstallmentCard(i,s.loans.first { it.id==i.loanId },today,busy,{if(i.paid)undo=i else vm.perform { vm.app.repo.paid(i.id,true) }},{selected=i.loanId;detailBack=page;page="detail"}) } } }
    }
   }
   "monthly" -> {
    val section=MonthSection.valueOf(monthFilter)
    val rows=s.monthlyItems(today,section)
    val total=rows.fold(0L){sum,i->Math.addExact(sum,s.amount(i))}
    LazyColumn(Modifier.fillMaxSize(),contentPadding=PaddingValues(16.dp),verticalArrangement=Arrangement.spacedBy(12.dp)) {
     item { Text("${fa(PersianCalendar.fromEpoch(today))} · ماه جاری",style=MaterialTheme.typography.titleMedium) }
     item { Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(6.dp)) {
      MonthSection.entries.forEach { tab -> FilterChip(section==tab,{monthFilter=tab.name},label={Text(tab.label,style=MaterialTheme.typography.labelSmall)},modifier=Modifier.weight(1f)) }
     } }
     item { Text("${fa(rows.size)} قسط · ${money(total)} تومان",style=MaterialTheme.typography.titleLarge) }
     item { Text("بر اساس سررسید در ماه شمسی جاری",style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onSurfaceVariant) }
     if(rows.isEmpty())item { Text(section.emptyMessage) }
     items(rows,key={it.id}) { i -> InstallmentCard(i,s.loans.first { it.id==i.loanId },today,busy,
      {if(i.paid)undo=i else vm.perform{vm.app.repo.paid(i.id,true)}},
      {selected=i.loanId;detailBack="monthly";page="detail"}) }
    }
   }
   "loans" -> {
    var filter by remember { mutableIntStateOf(0) }
    val loans=s.loans.sortedByDescending { it.createdAt }.filter { l -> val done=s.installments.filter { it.loanId==l.id }.all { it.paid }; filter==0 || (filter==1 && !done) || (filter==2 && done) }
    LazyColumn(Modifier.fillMaxSize(),contentPadding=PaddingValues(16.dp),verticalArrangement=Arrangement.spacedBy(12.dp)) {
     item { Action("＋ افزودن وام"){page="form"} }
     item { Row { listOf("همه","فعال","تسویه‌شده").forEachIndexed { n,t->FilterChip(filter==n,{filter=n},label={Text(t)},modifier=Modifier.padding(end=8.dp)) } } }
     if(loans.isEmpty())item { Text("وامی در این بخش وجود ندارد") }
     items(loans,key={it.id}) { loan ->
      val rows=s.installments.filter { it.loanId==loan.id }; val paid=rows.count { it.paid }; val next=rows.filterNot { it.paid }.minByOrNull { it.due }
      Card(onClick={selected=loan.id;detailBack="loans";page="detail"}) { Column(Modifier.fillMaxWidth().padding(16.dp),verticalArrangement=Arrangement.spacedBy(8.dp)) {
       Text(loan.title,style=MaterialTheme.typography.titleLarge);Text("قسط ماهانه: ${money(loan.amount)} تومان")
       Text("${fa(paid)} از ${fa(loan.count)} پرداخت شده · ${if(paid==loan.count)"تسویه‌شده" else "فعال"}")
       Text("مانده: ${money(s.remaining(loan.id))} تومان")
       if(next!=null)Text("نزدیک‌ترین پرداخت: ${fa(PersianCalendar.fromEpoch(next.due))}")
      } }
     }
    }
   }
   "form" -> LoanForm(s.policy("global"),busy,onCancel={page="loans"}) { draft -> vm.perform { val id=vm.app.repo.create(draft); kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Main) { selected=id; detailBack="loans";page="detail" } } }
   "detail" -> {
    val loan=s.loans.firstOrNull { it.id==selected }
    if(loan==null) { PageColumn {Text("این وام حذف شده است");Action("بازگشت به وام‌ها"){page="loans"}} }
    else LoanDetail(loan,s,today,busy,vm,{undo=it},{page=detailBack})
   }
   "settings" -> {
    var policy by remember(s.policies) { mutableStateOf(s.policy("global")) }
    PageColumn {
     Text("ظاهر برنامه",style=MaterialTheme.typography.titleLarge,fontWeight=FontWeight.Bold)
     Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(8.dp)) {
      listOf("SYSTEM" to "سیستم","LIGHT" to "روشن","DARK" to "تاریک").forEach { (mode,label) ->
       FilterChip(selected=s.settings.themeMode==mode,onClick={if(!busy)vm.perform { vm.app.repo.theme(mode) }},label={Text(label)},enabled=!busy,modifier=Modifier.weight(1f))
      }
     }
     Text("حالت سیستم از تنظیم روشن یا تاریک گوشی پیروی می‌کند.",style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onSurfaceVariant)
     HorizontalDivider()
     Text("یادآوری پیش‌فرض",style=MaterialTheme.typography.titleLarge)
     PolicyEditor(policy){policy=it}; Action("ذخیره تنظیم یادآوری",!busy) { vm.perform { vm.app.repo.policy("global",policy) } }
     Text("نسخه ۱٫۴٫۰ · بدون حساب و اتصال اینترنت\nپرداخت‌ها اعلام دستی شما هستند.",style=MaterialTheme.typography.bodySmall)
    }
   }
  }
  if(busy)LinearProgressIndicator(Modifier.fillMaxWidth())
 } }
 if(error!=null)Confirm("عملیات",error!!,"بستن",{vm.error.value=null}){vm.error.value=null}
 if(undo!=null)Confirm("برگشت پرداخت","قسط دوباره پرداخت‌نشده می‌شود و یادآوری آن طبق موعد فعال خواهد شد.","برگشت پرداخت",{undo=null}) { val i=undo!!;undo=null;vm.perform{vm.app.repo.paid(i.id,false)} }

}
@Composable private fun rememberSaveableCompat(initial:String)=androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(initial) }

@Composable fun InstallmentCard(i:Installment,loan:Loan,today:Long,busy:Boolean,onPay:()->Unit,onOpen:()->Unit) {
 val status=when {i.paid->"پرداخت‌شده";i.due<today->"عقب‌افتاده";i.due==today->"امروز";else->"آینده"}
 Card { Column(Modifier.fillMaxWidth().padding(16.dp),verticalArrangement=Arrangement.spacedBy(8.dp)) {
  TextButton(onOpen,contentPadding=PaddingValues(0.dp)){Text("${loan.title} · قسط ${fa(i.sequence)}",style=MaterialTheme.typography.titleMedium)}
  Text("${money(i.amountOverride ?: loan.amount)} تومان",style=MaterialTheme.typography.titleLarge)
  Text("${fa(PersianCalendar.fromEpoch(i.due))} · $status",color=if(!i.paid && i.due<today)MaterialTheme.colorScheme.error else if(i.paid)MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurfaceVariant)
  if(i.paid)Text(if(i.paidAt==null)"پرداخت اولیه؛ زمان واقعی نامشخص" else "ثبت پرداخت: ${fa(PersianCalendar.fromEpoch(Instant.ofEpochMilli(i.paidAt).atZone(IRAN).toLocalDate().toEpochDay()))}",style=MaterialTheme.typography.bodySmall)
  OutlinedButton(onPay,Modifier.fillMaxWidth().heightIn(min=48.dp),enabled=!busy){Text(if(i.paid)"برگشت ثبت پرداخت" else "✓ پرداخت شد")}
 } }
}

@Composable private fun MonthlyDashboardCard(title:String,amount:Long,count:Int,background:Color,foreground:Color,modifier:Modifier=Modifier,onClick:()->Unit) {
 Card(onClick=onClick,modifier=modifier,shape=RoundedCornerShape(18.dp),colors=CardDefaults.cardColors(containerColor=background),border=BorderStroke(1.dp,foreground.copy(alpha=0.10f))) {
  Column(Modifier.fillMaxWidth().padding(horizontal=8.dp,vertical=16.dp),verticalArrangement=Arrangement.spacedBy(8.dp),horizontalAlignment=Alignment.CenterHorizontally) {
   Text(title,color=foreground,style=MaterialTheme.typography.labelMedium,textAlign=TextAlign.Center)
   Text(money(amount),color=foreground,fontSize=15.sp,fontWeight=FontWeight.Bold,textAlign=TextAlign.Center,modifier=Modifier.fillMaxWidth())
   Text("تومان",color=foreground.copy(alpha=0.85f),style=MaterialTheme.typography.labelSmall)
   HorizontalDivider(color=foreground.copy(alpha=0.15f))
   Text("${fa(count)} قسط",color=foreground,style=MaterialTheme.typography.labelMedium,textAlign=TextAlign.Center)
  }
 }
}
