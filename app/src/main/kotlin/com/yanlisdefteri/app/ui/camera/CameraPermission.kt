package com.yanlisdefteri.app.ui.camera

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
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
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LifecycleResumeEffect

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
    var granted by remember { mutableStateOf(hasCameraPermission(context)) }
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
        granted = hasCameraPermission(context)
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

private fun hasCameraPermission(context: Context): Boolean =
    ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED

internal fun appSettingsIntent(context: Context): Intent =
    Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", context.packageName, null))
