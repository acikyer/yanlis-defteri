package com.yanlisdefteri.app.ui.scan

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.LocalActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavController
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import com.yanlisdefteri.app.scan.ScanState
import com.yanlisdefteri.app.scan.ScanViewModel
import com.yanlisdefteri.app.scan.ScannedQuestions
import com.yanlisdefteri.app.ui.components.openAppSettings
import com.yanlisdefteri.app.ui.navigation.QrScanRoute
import com.yanlisdefteri.app.ui.navigation.isCurrent

/** Kamerasız testlerde ekranın yerine başka içerik konabilir. */
internal typealias ScanContent = @Composable (ScanViewModel, onClose: () -> Unit, onOpenQuestion: (String) -> Unit) -> Unit

internal fun NavGraphBuilder.scanGraph(
    navController: NavController,
    questions: ScannedQuestions,
    onClose: () -> Unit,
    onOpenQuestion: (String) -> Unit,
    screen: ScanContent = { model, close, open -> ScanRoute(model, close, open) },
) {
    composable<QrScanRoute> { entry ->
        // Hızlı çift dokunuşta ikinci kez kapanmaz ve soru iki kez açılmaz.
        screen(
            viewModel { ScanViewModel(questions) },
            { if (navController.isCurrent(entry.id)) onClose() },
            { if (navController.isCurrent(entry.id)) onOpenQuestion(it) },
        )
    }
}

@Composable
internal fun ScanRoute(
    viewModel: ScanViewModel,
    onClose: () -> Unit,
    onOpenQuestion: (String) -> Unit,
) {
    val context = LocalContext.current
    val permission = rememberCameraPermission()
    val retry = rememberCameraRetry()
    val camera = rememberCameraSession(retry.attempt, viewModel::onCodes, retry::fail)
    val state by viewModel.state.collectAsStateWithLifecycle()
    val markers by viewModel.markers.collectAsStateWithLifecycle()
    BackHandler(enabled = state is ScanState.Found, onBack = viewModel::dismiss)
    val status =
        when {
            !context.packageManager.hasSystemFeature(PackageManager.FEATURE_CAMERA_ANY) -> CameraStatus.NO_CAMERA
            retry.failed && permission.status == CameraStatus.READY -> CameraStatus.FAILED
            else -> permission.status
        }
    ScanScreen(
        camera = status,
        state = state,
        markers = markers,
        torchOn = camera.torchOn,
        actions =
            ScanActions(
                onClose = onClose,
                onToggleTorch = camera::toggleTorch,
                onAnswer = viewModel::answer,
                onDismiss = viewModel::dismiss,
                onOpenQuestion = onOpenQuestion,
                onRequestPermission = permission.request,
                onOpenSettings = { openAppSettings(context) },
                onRetryCamera = retry::retry,
            ),
        preview = { modifier -> CameraPreview(camera, modifier) },
    )
}

private class CameraPermission(
    val status: CameraStatus,
    val request: () -> Unit,
)

@Composable
private fun rememberCameraPermission(): CameraPermission {
    val context = LocalContext.current
    val activity = LocalActivity.current

    fun granted() = ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED

    var status by rememberSaveable { mutableStateOf(if (granted()) CameraStatus.READY else CameraStatus.REQUESTING) }
    var asked by rememberSaveable { mutableStateOf(false) }
    val launcher =
        rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { result ->
            val canAskAgain =
                activity != null && ActivityCompat.shouldShowRequestPermissionRationale(activity, Manifest.permission.CAMERA)
            status = statusAfterRequest(result, canAskAgain)
        }
    val request = { launcher.launch(Manifest.permission.CAMERA) }
    val hasCamera = context.packageManager.hasSystemFeature(PackageManager.FEATURE_CAMERA_ANY)
    LaunchedEffect(Unit) {
        if (hasCamera && !asked && !granted()) {
            asked = true
            request()
        }
    }
    LifecycleResumeEffect(Unit) {
        status = statusOnResume(status, granted())
        onPauseOrDispose {}
    }
    return CameraPermission(status, request)
}
