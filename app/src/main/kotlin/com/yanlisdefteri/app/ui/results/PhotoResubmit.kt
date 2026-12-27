package com.yanlisdefteri.app.ui.results

/** Fotoğrafı sıraya alıp işlemeyi de başlatır; fotoğraf uygun değilse `false`. */
interface PhotoResubmit {
    suspend fun forceKeep(photoId: String): Boolean

    suspend fun retry(photoId: String): Boolean
}
