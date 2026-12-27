package com.yanlisdefteri.app.capture

import com.yanlisdefteri.app.processing.LabelProblem
import com.yanlisdefteri.data.DataContainer
import com.yanlisdefteri.data.db.PhotoEntity
import com.yanlisdefteri.data.db.PhotoState
import com.yanlisdefteri.data.db.ProcessingStep
import com.yanlisdefteri.data.db.QuestionEntity
import com.yanlisdefteri.data.db.QuestionStatus
import com.yanlisdefteri.data.db.TagState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import java.io.IOException
import java.time.Instant

/** İşlem sırasını veritabanından okur; [requeue] başarısız fotoğrafı yeniden sıraya alır. */
class DataPhotoQueue(
    private val data: DataContainer,
    override val labelProblem: Flow<LabelProblem?>,
    private val requeue: suspend (String) -> Boolean,
) : PhotoQueue {
    @OptIn(ExperimentalCoroutinesApi::class)
    private val currentBatch: Flow<List<QueueItem>> =
        data.photoQueue
            .observeCurrent()
            .map { it?.batchId }
            .distinctUntilChanged()
            .flatMapLatest(::batchItems)

    override val items: Flow<List<QueueItem>> =
        combine(currentBatch, data.photoQueue.observeProblems(), ::withEarlierProblems)
            .distinctUntilChanged()
            .flowOn(Dispatchers.Default)

    override val labelPending: Flow<List<QueueItem>> =
        combine(items, data.questions.observePendingTags(), ::pendingItems)
            .distinctUntilChanged()
            .flowOn(Dispatchers.Default)

    override suspend fun retry(photoId: String) {
        if (!requeue(photoId)) throw IOException("Fotoğraf yeniden sıraya alınamadı.")
    }

    private fun batchItems(batchId: String?): Flow<List<QueueItem>> {
        if (batchId == null) return flowOf(emptyList())
        return combine(data.photoQueue.observePhotos(batchId), data.questions.observeBatch(batchId), ::toItems)
    }

    private fun withEarlierProblems(
        current: List<QueueItem>,
        problems: List<PhotoEntity>,
    ): List<QueueItem> {
        val known = current.map { it.photoId }.toSet()
        return current + problems.filter { it.id !in known }.map { toItem(it, null).copy(earlier = true) }
    }

    private fun toItems(
        photos: List<PhotoEntity>,
        questions: List<QuestionEntity>,
    ): List<QueueItem> {
        // Onay bekleyen taslağı olan fotoğraf "kaydedildi" görünmez.
        val pending =
            questions
                .groupBy { it.photoId }
                .filterValues { of -> of.none { it.status == QuestionStatus.DRAFT } }
                .mapValues { (_, of) -> of.firstOrNull { it.tagState == TagState.PENDING }?.id }
        // Yeniden çekilenin eskisi parti sayımında olduğu gibi listede de görünmez.
        val replaced = photos.mapNotNull { it.replacesPhotoId }.toSet()
        return photos.filter { it.id !in replaced }.map { toItem(it, pending[it.id]) }
    }

    private fun toItem(
        photo: PhotoEntity,
        pendingQuestion: String?,
    ): QueueItem {
        val status = statusOf(photo.state, pendingQuestion != null)
        return QueueItem(
            photoId = photo.id,
            status = status,
            image = data.files.file(photo.originalFile),
            addedAt = Instant.ofEpochMilli(photo.importedAt),
            questionId = pendingQuestion.takeIf { status == QueueStatus.LABEL_PENDING },
            step = stepOf(photo.step).takeIf { status == QueueStatus.PROCESSING },
        )
    }

    // Eski partilerin fotoğraf kaydı okunamıyor; küçük görsel ve tarih sorudan alınır.
    private fun pendingItems(
        current: List<QueueItem>,
        questions: List<QuestionEntity>,
    ): List<QueueItem> {
        val known = current.associateBy { it.photoId }
        return questions
            .filter { it.status == QuestionStatus.SAVED }
            .map { question ->
                val chosen = question.subject != null && question.topicId != null
                known[question.photoId]?.copy(
                    status = QueueStatus.LABEL_PENDING,
                    questionId = question.id,
                    step = null,
                    lessonChosen = chosen,
                )
                    ?: QueueItem(
                        photoId = question.photoId,
                        status = QueueStatus.LABEL_PENDING,
                        image = data.files.file(question.thumbFile),
                        addedAt = Instant.ofEpochMilli(question.createdAt),
                        questionId = question.id,
                        lessonChosen = chosen,
                    )
            }.sortedBy { it.addedAt }
    }
}

private fun statusOf(
    state: PhotoState,
    labelPending: Boolean,
): QueueStatus =
    when (state) {
        PhotoState.QUEUED -> QueueStatus.QUEUED
        PhotoState.PROCESSING -> QueueStatus.PROCESSING
        PhotoState.DONE -> if (labelPending) QueueStatus.LABEL_PENDING else QueueStatus.READY
        PhotoState.RETAKE -> QueueStatus.RETAKE
        PhotoState.FAILED -> QueueStatus.FAILED
    }

private fun stepOf(step: ProcessingStep): QueueStep? =
    when (step) {
        ProcessingStep.MEASURING -> QueueStep.MEASURING
        ProcessingStep.ANALYZING -> QueueStep.ANALYZING
        ProcessingStep.CROPPING -> QueueStep.CROPPING
        ProcessingStep.STRAIGHTENING -> QueueStep.STRAIGHTENING
        ProcessingStep.CHECKING -> QueueStep.CHECKING
        ProcessingStep.SAVING -> QueueStep.SAVING
        ProcessingStep.WAITING, ProcessingStep.SHADOW, ProcessingStep.SHARPENING -> null
    }
