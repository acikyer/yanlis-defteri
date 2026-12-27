package com.yanlisdefteri.app.ui.image

import androidx.compose.ui.graphics.ImageBitmap

sealed interface PhotoState {
    data object Loading : PhotoState

    data object Unreadable : PhotoState

    data class Ready(
        val image: ImageBitmap,
    ) : PhotoState
}
