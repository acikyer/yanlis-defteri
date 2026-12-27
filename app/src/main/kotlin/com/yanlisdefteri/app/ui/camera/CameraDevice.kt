package com.yanlisdefteri.app.ui.camera

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.yanlisdefteri.app.camera.FrameReport
import java.io.File

enum class CameraError { MISSING, IN_USE, FAILED }

sealed interface CameraStatus {
    data object Starting : CameraStatus

    data class Ready(
        val hasFlash: Boolean,
    ) : CameraStatus

    data class Failed(
        val error: CameraError,
    ) : CameraStatus
}

/** Gerçek kamera CameraX'tir; ekran testleri sahtesini verir. */
interface CameraDevice {
    @Composable
    fun Preview(
        torchOn: Boolean,
        onStatus: (CameraStatus) -> Unit,
        onFrame: (FrameReport) -> Unit,
        modifier: Modifier,
    )

    fun takePhoto(
        target: File,
        onResult: (saved: Boolean) -> Unit,
    )
}
