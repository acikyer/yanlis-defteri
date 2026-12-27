package com.yanlisdefteri.app.ui.results

import com.yanlisdefteri.app.processing.LabelProblem
import com.yanlisdefteri.core.model.RetakeReason
import kotlinx.coroutines.flow.Flow
import java.time.LocalDate

data class DraftQuestion(
    val id: String,
    val photoId: String,
    val imagePath: String,
    val topicName: String?,
    val lowQuality: Boolean,
    val labelPending: Boolean,
    val duplicateOf: String?,
    val needsCheck: Boolean,
)

/** [retakeReason] yoksa fotoğraf işlenirken hata almıştır. */
data class FailedPhoto(
    val photoId: String,
    val imagePath: String,
    val retakeReason: RetakeReason? = null,
) {
    val canKeep: Boolean get() = retakeReason != null
    val canRetry: Boolean get() = retakeReason == null
}

data class ResultsSnapshot(
    val drafts: List<DraftQuestion> = emptyList(),
    val failed: List<FailedPhoto> = emptyList(),
    val processingCount: Int = 0,
    val labelProblem: LabelProblem? = null,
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
    /** Eş henüz deftere girmedi; aynı seçimde iki kopya. */
    val existingIsDraft: Boolean = false,
)

class PhotoActionRejectedException : IllegalStateException("Fotoğraf bu işleme uygun değil.")

interface ResultsGateway {
    fun observe(): Flow<ResultsSnapshot>

    /** İdempotenttir: kaydedilmiş kimlik yeniden gelirse kopya oluşmaz. [keepDuplicates] uyarılılara "ikisi de kalsın" yazar. */
    suspend fun saveAll(
        ids: List<String>,
        keepDuplicates: Boolean = false,
    )

    /** İş başlatılamazsa [PhotoActionRejectedException] atar; diğer fotoğraf işlemleri de öyle. */
    suspend fun keepAnyway(photoId: String)

    suspend fun retryPhoto(photoId: String)

    /** Fotoğrafı, yerini aldığı eski çekimlerle birlikte siler. */
    suspend fun discardPhoto(photoId: String)

    suspend fun discardDraft(questionId: String)

    /** Sorunun `duplicateOf` işaretini kaldırır. */
    suspend fun keepBoth(questionId: String)

    /** Soru ya da eşi yoksa `null`; eş silinince sorunun `duplicateOf` işareti de temizlenir. */
    fun observeDuplicate(questionId: String): Flow<DuplicatePair?>

    /** [observeDuplicate] gibi, ama soru defterdeyse; taslakta `null`. */
    fun observeSavedDuplicate(questionId: String): Flow<DuplicatePair?>

    /** Eşine karar verilmemiş defter sorusunu siler. */
    suspend fun discardSavedDuplicate(questionId: String)
}
