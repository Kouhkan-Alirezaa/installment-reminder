package com.local.installmentreminder.ui

import androidx.lifecycle.*
import com.local.installmentreminder.ReminderApp
import com.local.installmentreminder.domain.*
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*

class AppViewModel(val app:ReminderApp):ViewModel() {
 val snapshot=MutableStateFlow<Snapshot?>(null)
 val error=MutableStateFlow<String?>(null)
 val busy=MutableStateFlow(false)
 init { viewModelScope.launch { app.repo.init(); app.repo.snapshots.collect { snapshot.value=it } } }
 fun perform(action:suspend ()->Unit) { if(busy.value)return; viewModelScope.launch {
  busy.value=true
  try { withContext(Dispatchers.IO) { action() }; try { withContext(Dispatchers.IO) { app.reminders.reconcile() } } catch(_:Exception) { error.value="اطلاعات ذخیره شد؛ یادآوری زمان‌بندی نشد. برنامه را دوباره باز کنید" } }
  catch(e:Exception) { error.value=if(e is IllegalArgumentException || e is ArithmeticException) e.message?:"اطلاعات ورودی معتبر نیست" else "عملیات انجام نشد. اطلاعات را بررسی و دوباره تلاش کنید" }
  finally { busy.value=false }
 } }
}
