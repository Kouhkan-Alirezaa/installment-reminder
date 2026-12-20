package com.local.installmentreminder

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.activity.viewModels
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.lifecycleScope
import com.local.installmentreminder.ui.*
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.MutableStateFlow

class MainActivity:ComponentActivity() {
 val group=MutableStateFlow<Int?>(null)
 private val vm:AppViewModel by viewModels { object:ViewModelProvider.Factory { override fun <T:ViewModel> create(modelClass:Class<T>):T { @Suppress("UNCHECKED_CAST") return AppViewModel(application as ReminderApp) as T } } }
 override fun onCreate(savedInstanceState:Bundle?) { super.onCreate(savedInstanceState); readIntent(intent); setContent { val state by vm.snapshot.collectAsStateWithLifecycle(); ReminderTheme(state?.settings?.themeMode ?: "SYSTEM") { AppScreen(vm,group) } } }
 override fun onNewIntent(intent:Intent) { super.onNewIntent(intent); setIntent(intent); readIntent(intent) }
 private fun readIntent(i:Intent) { group.value=if(i.hasExtra("minute"))i.getIntExtra("minute",-1).takeIf { it in 0..1439 } else null }
 override fun onResume() { super.onResume(); lifecycleScope.launch(kotlinx.coroutines.Dispatchers.IO) { val app=application as ReminderApp; app.repo.init(); runCatching { app.reminders.reconcile() } } }
}
