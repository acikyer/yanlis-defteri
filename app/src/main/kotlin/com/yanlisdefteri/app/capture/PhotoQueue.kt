package com.yanlisdefteri.app.capture

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.io.File
import java.time.Instant

enum class QueueStatus { QUEUED, PROCESSING, READY, LABEL_PENDING, RETAKE, FAILED }

enum class QueueStep { MEASURING, ANALYZING, CROPPING, STRAIGHTENING, CHECKING, SAVING }

data class QueueItem(
    val photoId: String,
    val status: QueueStatus,
    val image: File?,
    val addedAt: Instant,
    /** Etiketi bekleyen ilk soru; yalnız [QueueStatus.LABEL_PENDING] için dolu olur. */
    val questionId: String? = null,
    /** Yalnız [QueueStatus.PROCESSING] için anlamlıdır. */
    val step: QueueStep? = null,
)

/** Son partinin fotoğrafları, eklenme sırasıyla. */
interface PhotoQueue {
    val items: Flow<List<QueueItem>>

    /** Etiket bekleyen fotoğraflar; gerçek sıra önceki partilerden kalanları da ekler. */
    val labelPending: Flow<List<QueueItem>>
        get() = items.map { list -> list.filter { it.status == QueueStatus.LABEL_PENDING } }

    suspend fun retry(photoId: String)
}
