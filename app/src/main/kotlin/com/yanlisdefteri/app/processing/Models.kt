package com.yanlisdefteri.app.processing

import com.yanlisdefteri.core.model.Subject

data class QueuedPhoto(
    val id: Long,
    val path: String,
    val attempt: Int,
    val forced: Boolean,
    val subjectHint: Subject?,
)

enum class RetakeReason { BLURRY, TOO_DARK, GLARE, CUT_OFF, NO_QUESTION }

sealed interface Inspection {
    data object Usable : Inspection

    data class Unusable(
        val reason: RetakeReason,
    ) : Inspection
}

/** Yapay zekânın araca verdiği komutlar; içeriğini yalnız düzenleme aracı bilir. */
interface EditPlan

data class QuestionLabels(
    val subject: Subject,
    val topic: String?,
)

data class PhotoAnalysis(
    val retake: RetakeReason?,
    val plan: EditPlan?,
    val labels: List<QuestionLabels>,
)

data class EditedQuestion(
    val imagePath: String,
)

data class ProcessedQuestion(
    val imagePath: String,
    val labels: QuestionLabels?,
    val lowQuality: Boolean,
)

data class PendingQuestion(
    val id: Long,
    val imagePath: String,
    val subjectHint: Subject?,
)

data class QueueProgress(
    val done: Int,
    val total: Int,
)

data class BatchResult(
    val readyQuestions: Int,
    val savedWithoutLabels: Int,
    val retakePhotos: Int,
    val failedPhotos: Int,
)

sealed interface VisionOutcome<out T> {
    data class Success<T>(
        val value: T,
    ) : VisionOutcome<T>

    data object NotConfigured : VisionOutcome<Nothing>

    data object Offline : VisionOutcome<Nothing>

    data object Temporary : VisionOutcome<Nothing>

    /** Anahtar ya da adres hatası. */
    data object Rejected : VisionOutcome<Nothing>

    /** Cevap çözülemedi. */
    data object Unreadable : VisionOutcome<Nothing>
}
