package com.yanlisdefteri.app.ui.theme

import android.graphics.Color
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.LocalActivity
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.yanlisdefteri.app.settings.ThemeMode
import com.yanlisdefteri.app.settings.ThemePreference

// Üç düğmeli gezinmede eski sürümlerin kullandığı varsayılan perdeler.
private val LightScrim = Color.argb(0xE6, 0xFF, 0xFF, 0xFF)
private val DarkScrim = Color.argb(0x80, 0x1B, 0x1B, 0x1B)

/** Tercih okunana kadar pencere zemini görünür; yanlış temayla bir kare çizilmez. */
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
    SystemBarAppearance(dark)
    YanlisDefteriTheme(darkTheme = dark, content = content)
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
