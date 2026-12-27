package com.yanlisdefteri.app.capture

import com.yanlisdefteri.app.processing.LabelProblem
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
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
    /** Etiketi bekleyen soru ([PhotoQueue.items] içinde fotoğrafın ilki); yalnız [QueueStatus.LABEL_PENDING] için dolu olur. */
    val questionId: String? = null,
    /** Yalnız [QueueStatus.PROCESSING] için anlamlıdır. */
    val step: QueueStep? = null,
    /** Önceki bir partiden kalan sorunlu fotoğraf; ilerleme sayımına girmez. */
    val earlier: Boolean = false,
    /** Ders ve konu ikisi de dolu; yalnız [PhotoQueue.labelPending] doldurur. */
    val lessonChosen: Boolean = false,
)

/** Son partinin fotoğrafları eklenme sırasıyla, ardından önceki partilerden kalan sorunlular. */
interface PhotoQueue {
    val items: Flow<List<QueueItem>>

    /** Etiket bekleyenler; gerçek sıra soru başına bir öğe verir, önceki partilerden kalanları da ekler. */
    val labelPending: Flow<List<QueueItem>>
        get() = items.map { list -> list.filter { it.status == QueueStatus.LABEL_PENDING } }

    /** Etiketlerin neden beklediği; sorun yoksa null. */
    val labelProblem: Flow<LabelProblem?>
        get() = flowOf(null)

    suspend fun retry(photoId: String)
}
