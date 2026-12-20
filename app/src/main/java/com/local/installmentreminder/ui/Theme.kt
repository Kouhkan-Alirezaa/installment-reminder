package com.local.installmentreminder.ui

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.*
import androidx.compose.material3.*
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.*
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import com.local.installmentreminder.R

private val LightColors=lightColorScheme(
 primary=Color(0xFF3159C5),onPrimary=Color.White,primaryContainer=Color(0xFFE8EEFF),onPrimaryContainer=Color(0xFF173B8A),
 secondary=Color(0xFF17694B),secondaryContainer=Color(0xFFDCF3E7),onSecondaryContainer=Color(0xFF105437),
 tertiary=Color(0xFF82581B),tertiaryContainer=Color(0xFFFFEED4),onTertiaryContainer=Color(0xFF68430C),
 background=Color(0xFFF5F7FC),surface=Color(0xFFFFFFFF),onBackground=Color(0xFF17243A),onSurface=Color(0xFF17243A),
 onSurfaceVariant=Color(0xFF59677E),surfaceVariant=Color(0xFFEAF0F8),outline=Color(0xFF758299),outlineVariant=Color(0xFFDCE3EF),
 surfaceContainer=Color(0xFFEDF1F9),surfaceContainerLow=Color(0xFFFFFFFF),surfaceContainerHigh=Color(0xFFE8EDF6),surfaceContainerHighest=Color(0xFFE1E8F3),
 error=Color(0xFFB42330),errorContainer=Color(0xFFFFE9E9),onErrorContainer=Color(0xFF8E1724)
)
private val DarkColors=darkColorScheme(
 primary=Color(0xFFACC6FF),onPrimary=Color(0xFF0A2B66),primaryContainer=Color(0xFF243A64),onPrimaryContainer=Color(0xFFDCE7FF),
 secondary=Color(0xFF8BDAB4),secondaryContainer=Color(0xFF163D31),onSecondaryContainer=Color(0xFFB8F1D3),
 tertiary=Color(0xFFEFC180),tertiaryContainer=Color(0xFF49351B),onTertiaryContainer=Color(0xFFFFDFAC),
 background=Color(0xFF0C1322),surface=Color(0xFF151F30),onBackground=Color(0xFFE6EDF9),onSurface=Color(0xFFE6EDF9),
 onSurfaceVariant=Color(0xFFB0BED3),surfaceVariant=Color(0xFF27354A),outline=Color(0xFF8392AA),outlineVariant=Color(0xFF33435B),
 surfaceContainer=Color(0xFF172337),surfaceContainerLow=Color(0xFF131E30),surfaceContainerHigh=Color(0xFF202E43),surfaceContainerHighest=Color(0xFF2B3A51),
 error=Color(0xFFFFB4BB),errorContainer=Color(0xFF51212B),onErrorContainer=Color(0xFFFFD9DE)
)
@Composable fun ReminderTheme(mode:String="SYSTEM",content:@Composable ()->Unit) {
 val dark=when(mode) { "DARK"->true;"LIGHT"->false;else->isSystemInDarkTheme() }
 val view=LocalView.current
 SideEffect {
  val activity=view.context as? Activity
  if(activity!=null) {
   @Suppress("DEPRECATION")
   val window=activity.window.apply {
    statusBarColor=(if(dark)DarkColors else LightColors).background.toArgb()
    navigationBarColor=(if(dark)DarkColors else LightColors).background.toArgb()
   }
   WindowCompat.getInsetsController(window,view).apply {
    isAppearanceLightStatusBars=!dark
    isAppearanceLightNavigationBars=!dark
   }
  }
 }
 val font=FontFamily(Font(R.font.vazirmatn));val base=Typography()
 val type=Typography(displayLarge=base.displayLarge.copy(fontFamily=font),headlineLarge=base.headlineLarge.copy(fontFamily=font),headlineMedium=base.headlineMedium.copy(fontFamily=font),headlineSmall=base.headlineSmall.copy(fontFamily=font),titleLarge=base.titleLarge.copy(fontFamily=font),titleMedium=base.titleMedium.copy(fontFamily=font),titleSmall=base.titleSmall.copy(fontFamily=font),bodyLarge=base.bodyLarge.copy(fontFamily=font),bodyMedium=base.bodyMedium.copy(fontFamily=font),bodySmall=base.bodySmall.copy(fontFamily=font),labelLarge=base.labelLarge.copy(fontFamily=font),labelMedium=base.labelMedium.copy(fontFamily=font),labelSmall=base.labelSmall.copy(fontFamily=font))
 CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
  MaterialTheme(colorScheme=if(dark)DarkColors else LightColors,typography=type,shapes=Shapes(small=RoundedCornerShape(12.dp),medium=RoundedCornerShape(18.dp),large=RoundedCornerShape(24.dp)),content=content)
 }
}
