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
    onCrop: (photoId: String) -> Unit,
    onEdited: () -> Unit,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val ready = state as? EditUiState.Ready
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { viewModel.onResume() }
    val resumed = isResumed()
    LaunchedEffect(ready?.done, resumed) {
        if (resumed && ready?.done == true) {
            viewModel.consumeDone()
            onEdited()
        }
    }
    LaunchedEffect(ready?.cropPhotoId, resumed) {
        val photoId = ready?.cropPhotoId
        if (resumed && photoId != null) {
            viewModel.consumeCrop()
            onCrop(photoId)
        }
    }
    val handle = { event: EditEvent ->
        viewModel.onEvent(event)
        when {
            event == EditEvent.Back && ready?.dirty != true && ready?.saving != true -> onBack()
            event == EditEvent.Discard -> onBack()
        }
    }
    BackHandler(enabled = ready != null && (ready.dirty || ready.saving)) { handle(EditEvent.Back) }
    EditScreen(state, handle)
}
