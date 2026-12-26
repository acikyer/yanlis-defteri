package com.yanlisdefteri.app.ui.edit

import com.yanlisdefteri.data.queue.PhotoQueueRepository

class DataPhotoLookup(
    private val photoQueue: PhotoQueueRepository,
) : PhotoLookup {
    override suspend fun originalFile(photoId: String): String? = photoQueue.get(photoId)?.originalFile
}
