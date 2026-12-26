package com.yanlisdefteri.app.ui.navigation

import kotlinx.serialization.Serializable

@Serializable
data class CameraRoute(
    val singleShot: Boolean = false,
    val retakePhotoId: String? = null,
)
