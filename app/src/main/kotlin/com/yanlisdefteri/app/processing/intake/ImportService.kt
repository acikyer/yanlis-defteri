package com.yanlisdefteri.app.processing.intake

import android.content.ContentResolver
import android.net.Uri
import com.yanlisdefteri.app.processing.work.ProcessingScheduler
import com.yanlisdefteri.core.model.Subject
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.File
import java.util.logging.Logger

data class ImportSummary(
    val photoIds: List<Long>,
    val unreadableCount: Int,
)

/** Gelen görselleri uygulama klasörüne kopyalayıp işlem sırasına koyar. */
class ImportService(
    resolver: ContentResolver,
    private val store: PhotoIntakeStore,
    private val scheduler: ProcessingScheduler,
    private val dispatcher: CoroutineDispatcher,
) {
    private val logger = Logger.getLogger(ImportService::class.java.name)
    private val copier = ImageCopier(resolver)

    suspend fun importImages(
        images: List<Uri>,
        subject: Subject?,
        replacesPhotoId: Long? = null,
    ): ImportSummary =
        withContext(dispatcher) {
            val files = copyAll(images)
            val ids = if (files.isEmpty()) emptyList() else enqueue(files, subject, replacesPhotoId)
            ImportSummary(ids, unreadableCount = images.size - files.size)
        }

    /** "Yine de kaydet". */
    suspend fun forceProcess(photoId: Long) = requeueAndStart { store.requeueForced(photoId) }

    suspend fun retry(photoId: Long) = requeueAndStart { store.requeue(photoId) }

    private suspend fun requeueAndStart(requeue: suspend () -> Unit) =
        withContext(dispatcher) {
            // Kayıt sıraya döndüyse iptal, işin başlatılmasını atlatmasın.
            withContext(NonCancellable) {
                requeue()
                scheduler.startProcessing()
            }
        }

    private suspend fun copyAll(images: List<Uri>): List<File> {
        val files = mutableListOf<File>()
        var finished = false
        try {
            for (image in images) {
                currentCoroutineContext().ensureActive()
                copier.copy(image, store.newPhotoFile())?.let { files += it }
            }
            currentCoroutineContext().ensureActive()
            finished = true
        } finally {
            if (!finished) files.forEach(::discard)
        }
        return files
    }

    private suspend fun enqueue(
        files: List<File>,
        subject: Subject?,
        replacesPhotoId: Long?,
    ): List<Long> =
        withContext(NonCancellable) {
            var saved = false
            val ids =
                try {
                    store.enqueue(files, subject, replacesPhotoId).also { saved = true }
                } finally {
                    if (!saved) files.forEach(::discard)
                }
            scheduler.startProcessing()
            ids
        }

    private fun discard(file: File) {
        if (file.exists() && !file.delete()) logger.warning("Dosya silinemedi: ${file.name}")
    }
}
