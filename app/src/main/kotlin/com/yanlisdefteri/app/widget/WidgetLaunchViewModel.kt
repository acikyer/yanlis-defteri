package com.yanlisdefteri.app.widget

import android.content.Intent
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Widget dokunuşunu bir kez işlenecek olay olarak tutar; yapılandırma değişiminden sağ çıkar. */
class WidgetLaunchViewModel : ViewModel() {
    private val mutablePending = MutableStateFlow<WidgetDestination?>(null)
    val pending: StateFlow<WidgetDestination?> = mutablePending.asStateFlow()

    /** Yeniden kurulan etkinliğin eski niyeti ikinci kez işlenmez. */
    fun onCreate(
        intent: Intent?,
        restored: Boolean,
    ) {
        if (!restored) onNewIntent(intent)
    }

    fun onNewIntent(intent: Intent?) {
        // Son uygulamalardan açılış eski niyeti yeniden getirir.
        if (intent == null || intent.flags and Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY != 0) return
        widgetDestination(intent)?.let { mutablePending.value = it }
    }

    fun consume() {
        mutablePending.value = null
    }
}

@Composable
internal fun WidgetLaunchEffect(
    launches: WidgetLaunchViewModel,
    open: (WidgetDestination) -> Unit,
) {
    val pending by launches.pending.collectAsStateWithLifecycle()
    LaunchedEffect(pending) {
        pending?.let {
            launches.consume()
            open(it)
        }
    }
}
