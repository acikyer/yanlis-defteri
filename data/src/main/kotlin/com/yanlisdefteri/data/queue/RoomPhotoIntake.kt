package com.yanlisdefteri.data.queue

import com.yanlisdefteri.core.edit.NormRect
import com.yanlisdefteri.data.NotebookStore
import com.yanlisdefteri.data.db.PhotoEntity
import com.yanlisdefteri.data.db.PhotoState
import com.yanlisdefteri.data.db.ProcessingStep
import com.yanlisdefteri.data.db.QuestionStatus
import java.util.UUID

internal class RoomPhotoIntake(
    private val store: NotebookStore,
) : PhotoIntake {
    private val photos = store.db.photos()

    override suspend fun enqueueRequest(
        photos: List<NewPhoto>,
        requestKey: String?,
    ): Enqueued {
        if (photos.isEmpty() && requestKey == null) return Enqueued(emptyList(), added = false)
        photos.forEach { store.files.file(it.originalFile) }
        return store.transaction {
            val earlier = requestKey?.let { stored(it) }.orEmpty()
            if (earlier.isEmpty() && photos.isNotEmpty()) {
                Enqueued(insert(photos, requestKey), added = true)
            } else {
                Enqueued(earlier, added = false)
            }
        }
    }

    override suspend fun deleteUnreferenced(files: List<String>) {
        val unused = store.transaction { files - referenced() }
        store.deleteFiles(unused)
    }

    private suspend fun referenced(): Set<String> {
        val archive = store.db.archive()
        return archive.referencedFiles().toSet()
    }

    private suspend fun stored(requestKey: String): List<String> = photos.idsOfRequest(requestKey)

    private suspend fun insert(
        added: List<NewPhoto>,
        requestKey: String?,
    ): List<String> {
        val batchId = store.openBatch()
        val last = photos.lastPosition()
        val rows =
            added.mapIndexed { index, new ->
                PhotoEntity(
                    id = UUID.randomUUID().toString(),
                    batchId = batchId,
                    position = last + index + 1,
                    source = new.source,
                    originalFile = new.originalFile,
                    importedAt = store.now(),
                    subjectHint = new.subjectHint,
                    regions = new.regions,
                    regionTurns = new.regionTurns,
                    replacesPhotoId = new.replacesPhotoId,
                    requestKey = requestKey,
                )
            }
        photos.insert(rows)
        return rows.map { it.id }
    }

    override suspend fun retry(photoId: String): Boolean =
        store.transaction {
            val photo = photos.get(photoId)?.takeIf { it.state == PhotoState.FAILED }
            if (photo != null) requeue(photo)
            photo != null
        }

    override suspend fun forceKeep(photoId: String): Boolean =
        store.transaction {
            val photo = photos.get(photoId)?.takeIf { it.state == PhotoState.RETAKE }
            if (photo != null) requeue(photo.copy(forceKeep = true))
            photo != null
        }

    override suspend fun reprocess(
        photoId: String,
        regions: List<NormRect>?,
        regionTurns: Int?,
    ): Boolean {
        val removed = mutableListOf<String>()
        val done =
            store.transaction {
                val photo = photos.get(photoId)?.takeIf { it.state != PhotoState.PROCESSING }
                val questions = store.db.questions().ofPhoto(photoId)
                val allowed = photo != null && questions.none { it.status == QuestionStatus.SAVED }
                if (photo != null && allowed) {
                    questions.forEach {
                        store.db.questions().delete(it.id)
                        removed += it.files
                    }
                    requeue(photo.copy(regions = regions, regionTurns = regionTurns))
                }
                allowed
            }
        store.deleteFiles(removed)
        return done
    }

    override suspend fun discard(photoId: String): Boolean {
        var removed = emptyList<String>()
        val done =
            store.transaction {
                val photo = photos.get(photoId)?.takeIf { it.state != PhotoState.PROCESSING }
                val unused = photo != null && photos.questionCount(photoId) == 0
                if (photo != null && unused) {
                    removed = store.removePhotoIfUnused(photo)
                    store.settleBatches()
                }
                unused
            }
        store.deleteFiles(removed)
        return done
    }

    private suspend fun requeue(photo: PhotoEntity) {
        val batchId = store.openBatch()
        photos.update(
            photo.copy(
                batchId = batchId,
                position = photos.lastPosition() + 1,
                state = PhotoState.QUEUED,
                step = ProcessingStep.WAITING,
                retakeCode = null,
                retakeEdge = null,
                attempts = 0,
            ),
        )
        store.db.batches().deleteEmpty()
    }
}
