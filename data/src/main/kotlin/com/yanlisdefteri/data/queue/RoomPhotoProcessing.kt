package com.yanlisdefteri.data.queue

import com.yanlisdefteri.core.model.RetakeReason
import com.yanlisdefteri.data.NotebookStore
import com.yanlisdefteri.data.db.PhotoEntity
import com.yanlisdefteri.data.db.PhotoState
import com.yanlisdefteri.data.db.ProcessingStep
import com.yanlisdefteri.data.db.QuestionFeaturesEntity
import com.yanlisdefteri.data.question.NewQuestion
import com.yanlisdefteri.data.question.toEntity

internal class RoomPhotoProcessing(
    private val store: NotebookStore,
) : PhotoProcessing {
    private val photos = store.db.photos()

    override suspend fun claimNext(): PhotoEntity? =
        store.transaction {
            photos
                .inState(PhotoState.QUEUED)
                .firstOrNull()
                ?.let { it.copy(state = PhotoState.PROCESSING, step = ProcessingStep.WAITING, attempts = it.attempts + 1) }
                ?.also { photos.update(it) }
        }

    override suspend fun updateStep(
        photoId: String,
        step: ProcessingStep,
    ) = store.transaction {
        processing(photoId)?.let { photos.update(it.copy(step = step)) } ?: Unit
    }

    override suspend fun complete(
        photoId: String,
        questions: List<NewQuestion>,
    ): List<String> {
        require(questions.isNotEmpty()) { "Sorusuz fotoğraf tamamlanamaz; yeniden çekim olarak işaretlenir." }
        questions.flatMap { listOf(it.image.imageFile, it.image.thumbFile) }.forEach { store.files.file(it) }
        val removed = mutableListOf<String>()
        val ids =
            store.transaction {
                val photo = processing(photoId) ?: return@transaction emptyList()
                val rows = questions.map { it.toEntity(photo, store.now(), store.today()) }
                store.db.questions().insert(rows)
                val features = rows.zip(questions) { row, new -> QuestionFeaturesEntity(row.id, new.image.contentHash) }
                store.db.questions().putFeatures(features)
                photos.update(photo.copy(state = PhotoState.DONE, step = ProcessingStep.WAITING))
                removed += removeReplaced(photo)
                store.settleBatches()
                rows.map { it.id }
            }
        store.deleteFiles(removed)
        return ids
    }

    override suspend fun markRetake(
        photoId: String,
        reason: RetakeReason,
    ) = store.transaction {
        val photo = processing(photoId) ?: return@transaction
        val edge = (reason as? RetakeReason.EdgeCut)?.edge
        photos.update(
            photo.copy(
                state = PhotoState.RETAKE,
                step = ProcessingStep.WAITING,
                retakeCode = reason.code.substringBefore(':'),
                retakeEdge = edge,
            ),
        )
        store.settleBatches()
    }

    override suspend fun fail(photoId: String): PhotoState? =
        store.transaction {
            val state = processing(photoId)?.let { giveBack(it) }
            store.settleBatches()
            state
        }

    override suspend fun release(photoId: String) =
        store.transaction {
            val photo = processing(photoId) ?: return@transaction
            photos.update(photo.copy(state = PhotoState.QUEUED, step = ProcessingStep.WAITING, attempts = photo.attempts - 1))
        }

    override suspend fun recoverInterrupted() =
        store.transaction {
            photos.inState(PhotoState.PROCESSING).forEach { giveBack(it) }
            store.settleBatches()
        }

    private suspend fun processing(photoId: String): PhotoEntity? =
        photos.get(photoId)?.takeIf {
            it.state == PhotoState.PROCESSING
        }

    private suspend fun giveBack(photo: PhotoEntity): PhotoState {
        val state = if (photo.attempts >= PhotoProcessing.MAX_ATTEMPTS) PhotoState.FAILED else PhotoState.QUEUED
        photos.update(photo.copy(state = state, step = ProcessingStep.WAITING))
        return state
    }

    /** Yeni çekim tutunca eski kötü çekimler ve dosyaları silinir. */
    private suspend fun removeReplaced(photo: PhotoEntity): List<String> {
        val removed = mutableListOf<String>()
        var replacedId = photo.replacesPhotoId
        while (replacedId != null) {
            val replaced = photos.get(replacedId) ?: break
            removed += store.removePhotoIfUnused(replaced)
            replacedId = replaced.replacesPhotoId
        }
        return removed
    }
}
