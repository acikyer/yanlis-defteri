package com.yanlisdefteri.app.processing

import com.yanlisdefteri.core.model.Subject
import kotlinx.coroutines.flow.Flow

interface PhotoQueue {
    val progress: Flow<QueueProgress>

    suspend fun currentProgress(): QueueProgress

    suspend fun recoverInterrupted()

    /** Tek işlemde QUEUED -> PROCESSING yapar ve deneme sayısını artırır. */
    suspend fun claimNext(): QueuedPhoto?

    /** Deneme hakkını geri verip sıraya döndürür. */
    suspend fun release(id: Long)

    /** Deneme sayısını koruyup sıranın sonuna koyar. */
    suspend fun retryLater(id: Long)

    /** Etiketsiz soru, [labelsPending] doğruysa PENDING, değilse OFF kaydedilir. */
    suspend fun complete(
        id: Long,
        questions: List<ProcessedQuestion>,
        labelsPending: Boolean,
    )

    suspend fun markRetake(
        id: Long,
        reason: RetakeReason,
    )

    suspend fun markFailed(id: Long)

    suspend fun closeBatch(): BatchResult

    /** QUEUED ya da yarım kalmış PROCESSING kayıt varsa doğrudur. */
    suspend fun hasWork(): Boolean
}

interface PhotoEditor {
    suspend fun inspect(photo: QueuedPhoto): Inspection

    suspend fun preview(photo: QueuedPhoto): ByteArray

    suspend fun applyStandard(photo: QueuedPhoto): List<EditedQuestion>

    /** Sorular [PhotoAnalysis.labels] ile aynı sırada döner. */
    suspend fun applyPlan(
        photo: QueuedPhoto,
        plan: EditPlan,
    ): List<EditedQuestion>
}

interface VisionAssistant {
    suspend fun analyze(
        preview: ByteArray,
        subjectHint: Subject?,
    ): VisionOutcome<PhotoAnalysis>

    suspend fun label(
        imagePath: String,
        subjectHint: Subject?,
    ): VisionOutcome<QuestionLabels>
}

interface LabelQueue {
    suspend fun nextPending(afterId: Long): PendingQuestion?

    suspend fun applyLabels(
        id: Long,
        labels: QuestionLabels,
    )

    suspend fun markUnlabelable(id: Long)

    suspend fun hasPending(): Boolean
}
