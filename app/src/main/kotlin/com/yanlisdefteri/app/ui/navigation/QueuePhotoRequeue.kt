package com.yanlisdefteri.app.ui.navigation

import com.yanlisdefteri.app.processing.intake.ImportService
import com.yanlisdefteri.app.ui.edit.PhotoRequeue
import com.yanlisdefteri.core.edit.NormRect
import com.yanlisdefteri.data.queue.BatchStatus

internal class QueuePhotoRequeue(
    private val photos: BatchStatus,
    private val importService: () -> ImportService,
) : PhotoRequeue {
    override suspend fun reprocess(
        photoId: String,
        regions: List<NormRect>,
        turns: Int,
    ): Boolean = importService().reprocess(photoId, regions, turns)

    override suspend fun addRegions(
        photoId: String,
        regions: List<NormRect>,
        turns: Int,
    ) {
        val photo = checkNotNull(photos.get(photoId)) { "Fotoğraf silinmiş" }
        importService().addRegions(photo, regions, turns)
    }
}
