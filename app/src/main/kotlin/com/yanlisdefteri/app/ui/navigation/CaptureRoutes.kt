package com.yanlisdefteri.app.ui.navigation

import kotlinx.serialization.Serializable

@Serializable
data class PdfPagesRoute(
    val uri: String,
)

@Serializable
data object SharedPhotosRoute

@Serializable
data object OfflineQueueRoute

/** `CameraRoute(singleShot = true)` çekilen dosyanın yolunu önceki ekrana bu anahtarla verir. */
const val CAPTURED_PHOTO_PATH = "captured_photo_path"
