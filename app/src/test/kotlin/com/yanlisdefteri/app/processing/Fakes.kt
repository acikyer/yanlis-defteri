package com.yanlisdefteri.app.processing

import com.yanlisdefteri.core.model.Subject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.yield

fun photo(
    id: Long,
    attempt: Int = 0,
    forced: Boolean = false,
) = QueuedPhoto(id, "photo$id.jpg", attempt, forced, Subject.MATH)

val mathLabels = QuestionLabels(Subject.MATH, "Üslü ifadeler")
val scienceLabels = QuestionLabels(Subject.SCIENCE, "Basınç")

object FakePlan : EditPlan

/** Porttan sızan gerçek bir TimeoutCancellationException üretir. */
suspend fun leakedTimeout(): CancellationException =
    try {
        withTimeout(1) { awaitCancellation() }
    } catch (e: TimeoutCancellationException) {
        e
    }

fun analysis(
    retake: RetakeReason? = null,
    plan: EditPlan? = FakePlan,
    labels: List<QuestionLabels> = listOf(mathLabels),
) = VisionOutcome.Success(PhotoAnalysis(retake, plan, labels))

data class Completion(
    val questions: List<ProcessedQuestion>,
    val labelsPending: Boolean,
)

class FakePhotoQueue(
    vararg photos: QueuedPhoto,
) : PhotoQueue {
    private val waiting = ArrayDeque(photos.toList())
    private val claimed = mutableMapOf<Long, QueuedPhoto>()

    val events = mutableListOf<String>()
    val completed = linkedMapOf<Long, Completion>()
    val retaken = mutableMapOf<Long, RetakeReason>()
    val failed = mutableListOf<Long>()
    val released = mutableListOf<Long>()
    var batch = BatchResult(0, 0, 0, 0)
    var closedBatches = 0
    var closeFailure: Exception? = null
    var onRecover: suspend () -> Unit = {}
    var onClaimed: suspend () -> Unit = {}
    var onComplete: suspend () -> Unit = {}
    var onClose: suspend () -> Unit = {}

    override val progress = MutableStateFlow(QueueProgress(0, photos.size))

    fun add(photo: QueuedPhoto) {
        waiting.addLast(photo)
        progress.value = progress.value.copy(total = progress.value.total + 1)
    }

    fun queued(): List<QueuedPhoto> = waiting.toList()

    fun claimEvents(): List<String> = events.filterNot { it.startsWith("complete") }

    override suspend fun currentProgress(): QueueProgress = progress.value

    override suspend fun recoverInterrupted() {
        onRecover()
        events += "recover"
        claimed.values.toList().forEach { waiting.addLast(it) }
        claimed.clear()
    }

    override suspend fun claimNext(): QueuedPhoto? {
        val next = waiting.removeFirstOrNull() ?: return null
        val running = next.copy(attempt = next.attempt + 1)
        claimed[running.id] = running
        events += "claim ${running.id}"
        onClaimed()
        return running
    }

    override suspend fun release(id: Long) {
        yield()
        released += id
        val photo = claimed.remove(id) ?: error("sahipsiz $id")
        waiting.addFirst(photo.copy(attempt = photo.attempt - 1))
    }

    override suspend fun retryLater(id: Long) {
        waiting.addLast(claimed.remove(id) ?: error("sahipsiz $id"))
    }

    override suspend fun complete(
        id: Long,
        questions: List<ProcessedQuestion>,
        labelsPending: Boolean,
    ) {
        onComplete()
        events += "complete $id"
        claimed.remove(id)
        completed[id] = Completion(questions, labelsPending)
        finishOne()
    }

    override suspend fun markRetake(
        id: Long,
        reason: RetakeReason,
    ) {
        claimed.remove(id)
        retaken[id] = reason
        finishOne()
    }

    override suspend fun markFailed(id: Long) {
        claimed.remove(id)
        failed += id
        finishOne()
    }

    override suspend fun closeBatch(): BatchResult {
        closeFailure?.let { throw it }
        onClose()
        closedBatches++
        return batch
    }

    override suspend fun hasWork(): Boolean = waiting.isNotEmpty() || claimed.isNotEmpty()

    private fun finishOne() {
        progress.value = progress.value.copy(done = progress.value.done + 1)
    }
}

class FakePhotoEditor : PhotoEditor {
    val standardCalls = mutableListOf<Long>()
    var inspection: suspend (QueuedPhoto) -> Inspection = { Inspection.Usable }
    var beforeStandard: suspend (QueuedPhoto) -> Unit = {}
    var planned: suspend (QueuedPhoto) -> List<EditedQuestion> = { listOf(EditedQuestion("plan${it.id}.jpg")) }

    override suspend fun inspect(photo: QueuedPhoto): Inspection = inspection(photo)

    override suspend fun preview(photo: QueuedPhoto): ByteArray = byteArrayOf(photo.id.toByte())

    override suspend fun applyStandard(photo: QueuedPhoto): List<EditedQuestion> {
        beforeStandard(photo)
        standardCalls += photo.id
        return listOf(EditedQuestion("standard${photo.id}.jpg"))
    }

    override suspend fun applyPlan(
        photo: QueuedPhoto,
        plan: EditPlan,
    ): List<EditedQuestion> = planned(photo)
}

class FakeVision : VisionAssistant {
    val analyzed = mutableListOf<Int>()
    val labelled = mutableListOf<String>()
    val analyses = ArrayDeque<VisionOutcome<PhotoAnalysis>>()
    var fallback: VisionOutcome<PhotoAnalysis> = analysis()
    var labelOutcome: suspend (String) -> VisionOutcome<QuestionLabels> = { VisionOutcome.Success(mathLabels) }

    override suspend fun analyze(
        preview: ByteArray,
        subjectHint: Subject?,
    ): VisionOutcome<PhotoAnalysis> {
        analyzed += preview.first().toInt()
        return analyses.removeFirstOrNull() ?: fallback
    }

    override suspend fun label(
        imagePath: String,
        subjectHint: Subject?,
    ): VisionOutcome<QuestionLabels> {
        labelled += imagePath
        return labelOutcome(imagePath)
    }
}

class FakeLabelQueue(
    vararg ids: Long,
) : LabelQueue {
    private val pending = ids.toMutableList()
    val applied = mutableMapOf<Long, QuestionLabels>()
    val unlabelable = mutableListOf<Long>()

    var onNext: suspend () -> Unit = {}

    fun add(id: Long) {
        pending += id
    }

    override suspend fun nextPending(afterId: Long): PendingQuestion? {
        onNext()
        return pending.filter { it > afterId }.minOrNull()?.let { PendingQuestion(it, "q$it.jpg", null) }
    }

    override suspend fun applyLabels(
        id: Long,
        labels: QuestionLabels,
    ) {
        pending -= id
        applied[id] = labels
    }

    override suspend fun markUnlabelable(id: Long) {
        pending -= id
        unlabelable += id
    }

    override suspend fun hasPending(): Boolean = pending.isNotEmpty()
}
