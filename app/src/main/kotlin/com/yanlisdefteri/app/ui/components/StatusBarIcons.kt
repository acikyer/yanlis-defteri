package com.yanlisdefteri.app.ui.components

import androidx.activity.compose.LocalActivity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat

internal class StatusBarRequest(
    darkIcons: Boolean,
) {
    var darkIcons by mutableStateOf(darkIcons)
}

internal class StatusBarRequests {
    private val active = mutableStateListOf<StatusBarRequest>()

    val darkIcons: Boolean? get() = active.lastOrNull()?.darkIcons

    fun add(request: StatusBarRequest) {
        active.add(request)
    }

    fun remove(request: StatusBarRequest) {
        active.remove(request)
    }
}

private val LocalStatusBarRequests =
    staticCompositionLocalOf<StatusBarRequests> { error("StatusBarHost bulunamadı") }

/** Pencereye yalnız burası yazar; ekranlar hangi sırayla kapanırsa kapansın en son etkin istek geçerli kalır. */
@Composable
internal fun StatusBarHost(
    defaultDarkIcons: Boolean,
    content: @Composable () -> Unit,
) {
    val requests = remember { StatusBarRequests() }
    CompositionLocalProvider(LocalStatusBarRequests provides requests, content = content)
    ApplyStatusBarIcons(requests, defaultDarkIcons)
}

@Composable
private fun ApplyStatusBarIcons(
    requests: StatusBarRequests,
    defaultDarkIcons: Boolean,
) {
    val window = LocalActivity.current?.window ?: return
    val view = LocalView.current
    val darkIcons = requests.darkIcons ?: defaultDarkIcons
    SideEffect { WindowCompat.getInsetsController(window, view).isAppearanceLightStatusBars = darkIcons }
}

/** Mavi başlıklı ekranlar durum çubuğunda açık simge ister; ekran kapanınca istek düşer. */
@Composable
fun StatusBarIcons(darkIcons: Boolean) {
    val requests = LocalStatusBarRequests.current
    val request = remember { StatusBarRequest(darkIcons) }
    SideEffect { request.darkIcons = darkIcons }
    DisposableEffect(requests, request) {
        requests.add(request)
        onDispose { requests.remove(request) }
    }
}
