package com.yanlisdefteri.app.capture

import kotlinx.coroutines.flow.Flow
import java.io.File
import java.time.Instant

enum class QueueStatus { QUEUED, PROCESSING, READY, LABEL_PENDING, RETAKE, FAILED }

data class QueueItem(
    val photoId: Long,
    val status: QueueStatus,
    val image: File?,
    val addedAt: Instant,
    /** Etiketi bekleyen ilk soru; yalnız [QueueStatus.LABEL_PENDING] için dolu olur. */
    val questionId: Long? = null,
)

/** Son partinin fotoğrafları, eklenme sırasıyla. */
interface PhotoQueue {
    val items: Flow<List<QueueItem>>

    suspend fun retry(photoId: Long)
}
