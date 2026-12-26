package com.yanlisdefteri.app.ui.navigation

import com.yanlisdefteri.app.ui.edit.PhotoRequeue
import com.yanlisdefteri.core.edit.NormRect
import com.yanlisdefteri.data.db.PhotoEntity
import com.yanlisdefteri.data.files.FileStore
import com.yanlisdefteri.data.files.StoreFolder
import com.yanlisdefteri.data.queue.NewPhoto
import com.yanlisdefteri.data.queue.PhotoQueueRepository
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext

internal class QueuePhotoRequeue(
    private val photoQueue: PhotoQueueRepository,
    private val files: FileStore,
    private val requeue: suspend (String, List<NormRect>) -> Boolean,
    private val startProcessing: () -> Unit,
    private val io: CoroutineDispatcher = Dispatchers.IO,
) : PhotoRequeue {
    override suspend fun reprocess(
        photoId: String,
        regions: List<NormRect>,
    ): Boolean = requeue(photoId, regions)

    /** Yeni çerçeveler, orijinalin kopyasıyla ayrı bir fotoğraf olarak sıraya girer. */
    override suspend fun addRegions(
        photoId: String,
        regions: List<NormRect>,
    ) = withContext(NonCancellable) {
        val photo = checkNotNull(photoQueue.get(photoId)) { "Fotoğraf silinmiş" }
        enqueueCopy(photo, regions)
    }

    private suspend fun enqueueCopy(
        photo: PhotoEntity,
        regions: List<NormRect>,
    ) = withContext(io) {
        val copy = copyOriginal(photo.originalFile)
        var added: String? = null
        var started = false
        try {
            val entry = NewPhoto(copy, photo.source, photo.subjectHint, regions)
            added = photoQueue.enqueue(listOf(entry)).single()
            startProcessing()
            started = true
        } finally {
            // Yarım kalan ekleme yeniden denenince aynı soru iki kez oluşmasın.
            if (!started) added?.let { photoQueue.discard(it) } ?: files.delete(listOf(copy))
        }
    }

    // İki fotoğraf aynı dosyayı paylaşırsa birinin silinmesi ötekini bozar.
    private fun copyOriginal(path: String): String {
        val source = files.file(path)
        files.requireFreeSpace(source.length())
        return files.write(StoreFolder.ORIGINALS, source.extension) { out -> source.inputStream().use { it.copyTo(out) } }
    }
}
