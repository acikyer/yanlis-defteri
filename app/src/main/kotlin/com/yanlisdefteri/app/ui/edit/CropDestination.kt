package com.yanlisdefteri.app.ui.edit

import androidx.activity.compose.BackHandler
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle

@Composable
fun CropDestination(
    viewModel: CropViewModel,
    onClose: () -> Unit,
    onSplit: () -> Unit,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val ready = state as? CropUiState.Ready
    val resumed = isResumed()
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { viewModel.onResume() }
    LaunchedEffect(ready?.done, resumed) {
        if (resumed && ready?.done == true) {
            viewModel.consumeDone()
            onSplit()
        }
    }
    val handle = { event: CropEvent ->
        viewModel.onEvent(event)
        val closes = event == CropEvent.Close && ready?.dirty != true && ready?.saving != true
        if (closes || event == CropEvent.Discard) onClose()
    }
    BackHandler(enabled = ready != null && (ready.dirty || ready.saving)) { handle(CropEvent.Close) }
    CropScreen(state, handle)
}
