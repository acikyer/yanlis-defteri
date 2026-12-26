package com.yanlisdefteri.app.ui.camera

import android.Manifest
import androidx.activity.compose.LocalActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.yanlisdefteri.app.ui.system.appSettingsIntent
import com.yanlisdefteri.app.ui.system.hasPermission

/** DENIED yeniden sorulabilir; BLOCKED yalnız ayarlardan açılır. */
enum class PermissionState { GRANTED, DENIED, BLOCKED }

class CameraPermission(
    val state: PermissionState,
    val request: () -> Unit,
    val openSettings: () -> Unit,
)

@Composable
fun rememberCameraPermission(): CameraPermission {
    val context = LocalContext.current
    val activity = LocalActivity.current
    var granted by remember { mutableStateOf(context.hasPermission(Manifest.permission.CAMERA)) }
    var blocked by rememberSaveable { mutableStateOf(false) }
    var asked by rememberSaveable { mutableStateOf(false) }
    val canExplain = { activity?.shouldShowRequestPermissionRationale(Manifest.permission.CAMERA) == true }
    val launcher =
        rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { result ->
            granted = result
            blocked = !result && !canExplain()
        }
    LaunchedEffect(Unit) {
        if (!granted && !asked) {
            asked = true
            launcher.launch(Manifest.permission.CAMERA)
        }
    }
    LifecycleResumeEffect(Unit) {
        granted = context.hasPermission(Manifest.permission.CAMERA)
        if (granted || canExplain()) blocked = false
        onPauseOrDispose {}
    }
    val state =
        when {
            granted -> PermissionState.GRANTED
            blocked -> PermissionState.BLOCKED
            else -> PermissionState.DENIED
        }
    return CameraPermission(
        state = state,
        request = { launcher.launch(Manifest.permission.CAMERA) },
        openSettings = { context.startActivity(appSettingsIntent(context)) },
    )
}
