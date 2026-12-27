package com.yanlisdefteri.app.gallery

import android.graphics.Bitmap
import android.net.Uri
import kotlinx.coroutines.flow.Flow

interface MediaGallery {
    /** En yeniden eskiye; okunamazsa IOException ya da SecurityException atar. */
    suspend fun photoIds(): List<Long>

    fun uriFor(id: Long): Uri

    fun changes(): Flow<Unit>

    suspend fun thumbnail(
        uri: Uri,
        sizePx: Int,
    ): Bitmap?
}
