package com.yanlisdefteri.app.ui.tagging

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.flow.StateFlow

@Composable
fun TaggingRoute(
    viewModel: TaggingViewModel,
    capturedPhotoPath: StateFlow<String?>,
    onCapturedPhotoRead: () -> Unit,
    onBack: () -> Unit,
    onShare: () -> Unit,
    onTakeSolutionPhoto: () -> Unit,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val captured by capturedPhotoPath.collectAsStateWithLifecycle()
    val picker =
        rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
            if (uri != null) viewModel.onEvent(TaggingEvent.AttachSolution(SolutionSource.Gallery(uri)))
        }
    LaunchedEffect(captured) {
        captured?.let {
            // Önce saklanır, sonra gezinme kaydından silinir.
            viewModel.onEvent(TaggingEvent.AttachSolution(SolutionSource.CameraFile(it)))
            onCapturedPhotoRead()
        }
    }
    LaunchedEffect(state.finished) {
        if (state.finished) onBack()
    }
    TaggingScreen(
        state = state,
        onEvent = viewModel::onEvent,
        exits =
            TaggingExits(
                onBack = onBack,
                onShare = onShare,
                onTakePhoto = onTakeSolutionPhoto,
                onPickPhoto = {
                    picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                },
            ),
    )
}
