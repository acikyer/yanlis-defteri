package com.yanlisdefteri.app.ui.camera

import android.os.SystemClock
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.yanlisdefteri.app.ui.components.StatusBarIcons

@Composable
fun CameraScreen(
    viewModel: CameraViewModel,
    onClose: () -> Unit,
    onFinished: () -> Unit,
    onCaptured: (path: String) -> Unit,
    modifier: Modifier = Modifier,
    camera: CameraDevice = rememberCameraXDevice(),
    permission: CameraPermission = rememberCameraPermission(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    // Kare değeri yalnız çizimde okunur; her analiz karesi ekranı yeniden kurmaz.
    val frame = viewModel.frame.collectAsStateWithLifecycle()
    var status by remember { mutableStateOf<CameraStatus>(CameraStatus.Starting) }
    val finished by rememberUpdatedState(onFinished)
    val captured by rememberUpdatedState(onCaptured)
    val closed by rememberUpdatedState(onClose)
    BackHandler { viewModel.requestExit(CameraExit.CLOSE) }
    LaunchedEffect(state.outcome) {
        val outcome = state.outcome ?: return@LaunchedEffect
        viewModel.onOutcomeHandled()
        when (outcome) {
            CameraOutcome.Finished -> finished()
            CameraOutcome.Closed -> closed()
            is CameraOutcome.Captured -> captured(outcome.path)
        }
    }
    StatusBarIcons(darkIcons = false)
    CameraContent(
        state = state,
        permission = permission.state,
        status = status,
        frame = { frame.value },
        actions =
            CameraActions(
                close = { viewModel.requestExit(CameraExit.CLOSE) },
                done = { viewModel.requestExit(CameraExit.DONE) },
                closeAnyway = viewModel::closeAnyway,
                shutter = {
                    viewModel.startCapture()?.let { file ->
                        camera.takePhoto(file) { saved ->
                            if (saved) viewModel.onPhotoSaved(file) else viewModel.onCaptureFailed(file)
                        }
                    }
                },
                toggleTorch = viewModel::toggleTorch,
                retry = viewModel::retry,
                requestPermission = permission.request,
                openSettings = permission.openSettings,
            ),
        modifier = modifier,
    ) {
        camera.Preview(
            torchOn = state.torchOn,
            onStatus = { status = it },
            onFrame = { viewModel.onFrame(it, SystemClock.elapsedRealtime()) },
            modifier = Modifier.fillMaxSize(),
        )
    }
}
