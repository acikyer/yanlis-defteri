package com.yanlisdefteri.app.ui.results

import kotlinx.coroutines.flow.Flow
import java.time.LocalDate

enum class FailureReason { BLURRY, GLARE, LOW_RESOLUTION, EDGE_CUT, COVERED, UNREADABLE_FILE, PROCESSING_ERROR }

data class DraftQuestion(
    val id: Long,
    val photoId: Long,
    val imagePath: String,
    val topicName: String?,
    val lowQuality: Boolean,
    val labelPending: Boolean,
    val duplicateOf: Long?,
)

data class FailedPhoto(
    val photoId: Long,
    val imagePath: String,
    val reason: FailureReason,
)

data class ResultsSnapshot(
    val drafts: List<DraftQuestion> = emptyList(),
    val failed: List<FailedPhoto> = emptyList(),
    val processingCount: Int = 0,
)

/** [topicName], [reviewCount] ve [failedCount] defterdeki soruya aittir. */
data class DuplicatePair(
    val newImagePath: String,
    val existingImagePath: String,
    val newAddedOn: LocalDate,
    val existingAddedOn: LocalDate,
    val topicName: String?,
    val reviewCount: Int,
    val failedCount: Int,
)

interface ResultsGateway {
    fun observe(): Flow<ResultsSnapshot>

    /** İdempotenttir: kaydedilmiş kimlik yeniden gelirse kopya oluşmaz. */
    suspend fun saveAll(ids: List<Long>)

    suspend fun keepAnyway(photoId: Long)

    suspend fun discardDraft(questionId: Long)

    /** Sorunun `duplicateOf` işaretini kaldırır. */
    suspend fun keepBoth(questionId: Long)

    /** Soru ya da eşi yoksa `null`; eş silinince sorunun `duplicateOf` işareti de temizlenir. */
    fun observeDuplicate(questionId: Long): Flow<DuplicatePair?>
}
