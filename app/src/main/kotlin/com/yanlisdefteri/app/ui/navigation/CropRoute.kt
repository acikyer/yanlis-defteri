package com.yanlisdefteri.app.ui.navigation

import kotlinx.serialization.Serializable

@Serializable
data class CropRoute(
    val photoId: Long,
    val questionId: Long? = null,
)
