package com.yanlisdefteri.app.processing.intake

import android.content.ContentResolver
import android.net.Uri
import com.yanlisdefteri.app.processing.ensureActiveOrCleanUp
import com.yanlisdefteri.app.processing.work.ProcessingScheduler
import com.yanlisdefteri.core.edit.NormRect
import com.yanlisdefteri.core.model.Subject
import com.yanlisdefteri.data.db.PhotoEntity
import com.yanlisdefteri.data.db.PhotoSource
import com.yanlisdefteri.data.files.FileStore
import com.yanlisdefteri.data.queue.Enqueued
import com.yanlisdefteri.data.queue.NewPhoto
import com.yanlisdefteri.data.queue.PhotoIntake
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.util.logging.Level
import java.util.logging.Logger

/** [alreadySaved] ise istek önceki bir çağrıda kaydedilmiştir ve eksik sayısı bilinmez. */
data class ImportSummary(
    val photoIds: List<String>,
    val unreadableCount: Int,
    val alreadySaved: Boolean = false,
)

/** Gelen görselleri uygulama klasörüne kopyalayıp işlem sırasına koyar. */
class ImportService(
    resolver: ContentResolver,
    private val files: FileStore,
    private val intake: PhotoIntake,
    private val scheduler: ProcessingScheduler,
    private val dispatcher: CoroutineDispatcher,
) {
    private val copier = ImageCopier(resolver, files)
    private val logger = Logger.getLogger(ImportService::class.java.name)

    /** Yer yoksa ya da yazılamazsa fırlatır; kaydedilemeyen görseller yeni [requestKey] ile gönderilir. */
    suspend fun importImages(
        images: List<Uri>,
        subject: Subject?,
        source: PhotoSource,
        replacesPhotoId: String? = null,
        requestKey: String? = null,
    ): ImportSummary =
        withContext(dispatcher) {
            // Tekrar denemede kopyalamadan bakılır; dolu disk kaydedilmiş isteği düşürmesin.
            val earlier = requestKey?.let { enqueue(emptyList(), it) }?.takeIf { it.ids.isNotEmpty() }
            val result =
                earlier ?: run {
                    val photos =
                        copyAll(images).map {
                            NewPhoto(it, source, subjectHint = subject, replacesPhotoId = replacesPhotoId)
                        }
                    if (photos.isEmpty() && requestKey == null) {
                        Enqueued(emptyList(), added = false)
                    } else {
                        enqueue(photos, requestKey)
                    }
                }
            val alreadySaved = result.ids.isNotEmpty() && !result.added
            val unreadableCount = if (alreadySaved) 0 else images.size - result.ids.size
            ImportSummary(result.ids, unreadableCount, alreadySaved)
        }

    /** Aynı görselden yalnız yeni çerçeveleri işleyen kayıt açar; var olan sorulara dokunmaz. */
    suspend fun addRegions(
        photo: PhotoEntity,
        regions: List<NormRect>,
        regionTurns: Int? = null,
    ): String {
        require(regions.isNotEmpty()) { "En az bir çerçeve gerekli" }
        val added =
            NewPhoto(
                photo.originalFile,
                photo.source,
                subjectHint = photo.subjectHint,
                regions = regions,
                regionTurns = regionTurns,
            )
        currentCoroutineContext().ensureActive()
        // Dağıtıcıdan NonCancellable içinde dönülür; yazılmış kaydın sonucu iptale kurban gitmez.
        return withContext(NonCancellable) {
            withContext(dispatcher) {
                intake.enqueue(listOf(added)).single().also { startQuietly() }
            }
        }
    }

    // Kayıt sıradadır; kurulamayan işi sonraki açılış kurar.
    @Suppress("TooGenericExceptionCaught")
    private suspend fun startQuietly() {
        try {
            scheduler.startProcessing()
        } catch (e: Exception) {
            ensureActiveOrCleanUp()
            logger.log(Level.WARNING, "İşleme başlatılamadı", e)
        }
    }

    /** "Yine de kaydet". */
    suspend fun forceKeep(photoId: String): Boolean = requeueAndStart { intake.forceKeep(photoId) }

    suspend fun retry(photoId: String): Boolean = requeueAndStart { intake.retry(photoId) }

    suspend fun reprocess(
        photoId: String,
        regions: List<NormRect>?,
        regionTurns: Int? = null,
    ): Boolean = requeueAndStart { intake.reprocess(photoId, regions, regionTurns) }

    private suspend fun requeueAndStart(requeue: suspend () -> Boolean): Boolean =
        withContext(dispatcher) {
            // Kayıt sıraya döndüyse iptal, işin başlatılmasını atlatmasın.
            withContext(NonCancellable) {
                requeue().also { if (it) startQuietly() }
            }
        }

    private suspend fun copyAll(images: List<Uri>): List<String> {
        val copies = mutableListOf<String>()
        var finished = false
        try {
            for (image in images) {
                currentCoroutineContext().ensureActive()
                copier.copy(image)?.let { copies += it }
            }
            currentCoroutineContext().ensureActive()
            finished = true
        } finally {
            if (!finished) files.delete(copies)
        }
        return copies
    }

    private suspend fun enqueue(
        photos: List<NewPhoto>,
        requestKey: String?,
    ): Enqueued =
        withContext(NonCancellable) {
            val copies = photos.map { it.originalFile }
            var saved = false
            val result =
                try {
                    intake.enqueueRequest(photos, requestKey).also { saved = true }
                } finally {
                    if (!saved) files.delete(copies)
                }
            if (result.ids.isNotEmpty()) startQuietly()
            if (requestKey != null && copies.isNotEmpty()) deleteUnreferencedQuietly(copies)
            result
        }

    // Kayıt yazıldı; silinemeyen kopyayı sonraki yetim dosya temizliği kaldırır.
    @Suppress("TooGenericExceptionCaught")
    private suspend fun deleteUnreferencedQuietly(copies: List<String>) {
        try {
            intake.deleteUnreferenced(copies)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            // İstisna iletisi dosya yolu taşıyabilir; yalnız türü yazılır.
            logger.log(Level.WARNING, "Kullanılmayan kopyalar silinemedi: {0}", e.javaClass.simpleName)
        }
    }
}
