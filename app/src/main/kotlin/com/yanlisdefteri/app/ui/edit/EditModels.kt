package com.yanlisdefteri.app.ui.edit

import androidx.compose.ui.graphics.ImageBitmap
import kotlinx.serialization.Serializable

const val MAX_TILT = 15f
const val MAX_STRENGTH = 100

/** `useOriginal` açıkken fotoğrafa hiçbir işlem uygulanmaz. */
@Serializable
data class EditSettings(
    val useOriginal: Boolean = false,
    val quarterTurns: Int = 0,
    val tiltDegrees: Float = 0f,
    val shadow: Int = 0,
    val sharpness: Int = 0,
    val erasePen: Boolean = false,
)

data class EditSource(
    val photoId: String,
    val settings: EditSettings,
    val automaticSettings: EditSettings,
    val aiAdjusted: Boolean,
)

data class EditPreview(
    val before: ImageBitmap,
    val after: ImageBitmap,
    val dpi: Int,
)

data class CropFrame(
    val questionId: String?,
    val box: CropBox,
)

data class CropSource(
    val photo: ImageBitmap,
    val frames: List<CropFrame>,
)
