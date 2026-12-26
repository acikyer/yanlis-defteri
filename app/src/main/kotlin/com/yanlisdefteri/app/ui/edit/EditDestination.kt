package com.yanlisdefteri.app.ui.edit

import androidx.activity.compose.BackHandler
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle

@Composable
fun EditDestination(
    viewModel: EditViewModel,
    onBack: () -> Unit,
    onCrop: (photoId: Long) -> Unit,
    onEdited: () -> Unit,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val ready = state as? EditUiState.Ready
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { viewModel.onResume() }
    LaunchedEffect(ready?.done) {
        if (ready?.done == true) {
            viewModel.consumeDone()
            onEdited()
        }
    }
    val handle = { event: EditEvent ->
        viewModel.onEvent(event)
        when {
            event == EditEvent.Back && ready?.dirty != true && ready?.saving != true -> onBack()
            event == EditEvent.Discard -> onBack()
            event == EditEvent.Crop && ready != null -> onCrop(ready.source.photoId)
        }
    }
    BackHandler(enabled = ready != null && (ready.dirty || ready.saving)) { handle(EditEvent.Back) }
    EditScreen(state, handle)
}
