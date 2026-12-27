package com.yanlisdefteri.app.ui.scan

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.LifecycleResumeEffect

/** [attempt] değişince kamera oturumu baştan kurulur. */
internal class CameraRetry {
    var failed by mutableStateOf(false)
        private set
    var attempt by mutableIntStateOf(0)
        private set

    fun fail() {
        failed = true
    }

    fun retry() {
        if (!failed) return
        failed = false
        attempt++
    }
}

@Composable
internal fun rememberCameraRetry(): CameraRetry {
    val camera = remember { CameraRetry() }
    LifecycleResumeEffect(camera) {
        camera.retry()
        onPauseOrDispose {}
    }
    return camera
}
