package com.yanlisdefteri.app.ui.camera

import androidx.compose.ui.graphics.ImageBitmap
import com.yanlisdefteri.app.camera.FrameHint

enum class CameraMode { NORMAL, SINGLE_SHOT, RETAKE }

enum class CaptureError { CAPTURE, STORAGE, UNREADABLE, ADD }

/** Ekrandan çıkış isteği: Kapat ya da sistem geri [CLOSE], Bitti [DONE]. */
enum class CameraExit { CLOSE, DONE }

sealed interface CameraOutcome {
    data object Finished : CameraOutcome

    data object Closed : CameraOutcome

    data class Captured(
        val path: String,
    ) : CameraOutcome
}

data class CameraUiState(
    val mode: CameraMode = CameraMode.NORMAL,
    val count: Int = 0,
    val thumbnail: ImageBitmap? = null,
    val capturing: Boolean = false,
    /** Tek çekimlik kiplerde fotoğraf teslim edilirken yeni çekim alınmaz. */
    val locked: Boolean = false,
    val torchOn: Boolean = false,
    val hint: FrameHint? = null,
    val error: CaptureError? = null,
    val canRetry: Boolean = false,
    /** Sıfırdan büyükse çıkmadan önce bu kadar eklenemeyen fotoğrafın silineceği sorulur. */
    val discardCount: Int = 0,
    val outcome: CameraOutcome? = null,
)
