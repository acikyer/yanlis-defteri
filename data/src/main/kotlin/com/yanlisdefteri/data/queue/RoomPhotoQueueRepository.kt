package com.yanlisdefteri.data.queue

import com.yanlisdefteri.data.NotebookStore
import com.yanlisdefteri.data.db.BatchProgress
import com.yanlisdefteri.data.db.PhotoEntity
import kotlinx.coroutines.flow.Flow

internal class RoomBatchStatus(
    private val store: NotebookStore,
) : BatchStatus {
    override fun observeCurrent(): Flow<BatchProgress?> = store.db.batches().observeLatest()

    override suspend fun unnotified(): List<BatchProgress> = store.db.batches().unnotified()

    override suspend fun markNotified(batchId: String) = store.db.batches().markNotified(batchId, store.now())

    override suspend fun get(photoId: String): PhotoEntity? = store.db.photos().get(photoId)

    override fun observePhotos(batchId: String): Flow<List<PhotoEntity>> = store.db.photos().observeBatch(batchId)

    override fun observeProblems(): Flow<List<PhotoEntity>> = store.db.photos().observeProblems()
}

internal class RoomPhotoQueueRepository(
    store: NotebookStore,
) : PhotoQueueRepository,
    PhotoIntake by RoomPhotoIntake(store),
    PhotoProcessing by RoomPhotoProcessing(store),
    BatchStatus by RoomBatchStatus(store)
