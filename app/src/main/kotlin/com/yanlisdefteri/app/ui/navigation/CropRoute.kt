package com.yanlisdefteri.app.ui.navigation

import kotlinx.serialization.Serializable

@Serializable
data class CropRoute(
    val photoId: String,
    val questionId: String? = null,
)
