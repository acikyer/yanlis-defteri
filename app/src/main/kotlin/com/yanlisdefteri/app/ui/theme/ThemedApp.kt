package com.yanlisdefteri.app.ui.theme

import android.app.UiModeManager
import android.graphics.Color
import android.os.Build
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.LocalActivity
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.core.graphics.drawable.toDrawable
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.yanlisdefteri.app.settings.ThemePreference
import com.yanlisdefteri.data.settings.ThemeMode

// Üç düğmeli gezinmede eski sürümlerin kullandığı varsayılan perdeler.
private val LightScrim = Color.argb(0xE6, 0xFF, 0xFF, 0xFF)
private val DarkScrim = Color.argb(0x80, 0x1B, 0x1B, 0x1B)

/** Tercih okunana kadar içerik çizilmez; o sırada telefonun temasındaki pencere zemini görünür. */
@Composable
fun ThemedApp(
    preference: ThemePreference,
    content: @Composable () -> Unit,
) {
    val mode by preference.mode.collectAsStateWithLifecycle(initialValue = null)
    val current = mode ?: return
    val dark =
        when (current) {
            ThemeMode.SYSTEM -> isSystemInDarkTheme()
            ThemeMode.LIGHT -> false
            ThemeMode.DARK -> true
        }
    ApplicationNightMode(current)
    WindowBackground(dark)
    SystemBarAppearance(dark)
    YanlisDefteriTheme(darkTheme = dark, content = content)
}

// Platforma bildirilirse sonraki açılışta ilk pencere de seçilen temayla gelir.
@Composable
private fun ApplicationNightMode(mode: ThemeMode) {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return
    val context = LocalContext.current
    var reported by rememberSaveable { mutableStateOf<ThemeMode?>(null) }
    LaunchedEffect(mode) {
        if (reported == mode) return@LaunchedEffect
        val night =
            when (mode) {
                ThemeMode.SYSTEM -> UiModeManager.MODE_NIGHT_AUTO
                ThemeMode.LIGHT -> UiModeManager.MODE_NIGHT_NO
                ThemeMode.DARK -> UiModeManager.MODE_NIGHT_YES
            }
        context.getSystemService(UiModeManager::class.java)?.setApplicationNightMode(night)
        reported = mode
    }
}

// Eski sürümlerde pencere zemini telefonun temasından gelir.
@Composable
private fun WindowBackground(dark: Boolean) {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) return
    val window = (LocalActivity.current ?: return).window
    DisposableEffect(window, dark) {
        val colors = if (dark) DarkAppColors else LightAppColors
        window.setBackgroundDrawable(colors.background.toArgb().toDrawable())
        onDispose {}
    }
}

// Sistem çubukları telefonun değil, seçilen temanın rengine uymalı.
@Composable
private fun SystemBarAppearance(dark: Boolean) {
    val activity = LocalActivity.current as? ComponentActivity ?: return
    DisposableEffect(activity, dark) {
        activity.enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT) { dark },
            navigationBarStyle = SystemBarStyle.auto(LightScrim, DarkScrim) { dark },
        )
        onDispose {}
    }
}
