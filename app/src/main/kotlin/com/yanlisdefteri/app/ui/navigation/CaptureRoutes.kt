package com.yanlisdefteri.app.ui.navigation

import kotlinx.serialization.Serializable

/** [singleShot] çekimi sıraya koymaz, yolunu önceki ekrana [CAPTURED_PHOTO_PATH] ile verir. */
@Serializable
data class CameraRoute(
    val singleShot: Boolean = false,
    val retakePhotoId: Long? = null,
)

@Serializable
data object GalleryRoute

@Serializable
data class PdfPagesRoute(
    val uri: String,
)

@Serializable
data object SharedPhotosRoute

@Serializable
data object QueueRoute

@Serializable
data object OfflineQueueRoute

const val CAPTURED_PHOTO_PATH = "captured_photo_path"
