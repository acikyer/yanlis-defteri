package com.yanlisdefteri.data.queue

import com.yanlisdefteri.core.edit.NormRect
import com.yanlisdefteri.core.model.RetakeReason
import com.yanlisdefteri.core.model.Subject
import com.yanlisdefteri.data.db.BatchProgress
import com.yanlisdefteri.data.db.PhotoEntity
import com.yanlisdefteri.data.db.PhotoSource
import com.yanlisdefteri.data.db.PhotoState
import com.yanlisdefteri.data.db.ProcessingStep
import com.yanlisdefteri.data.question.NewQuestion
import kotlinx.coroutines.flow.Flow

/** [originalFile] dosya deposundaki göreli yoldur; çağıran kopyayı kuyruktan önce yazar. */
data class NewPhoto(
    val originalFile: String,
    val source: PhotoSource,
    val subjectHint: Subject? = null,
    val regions: List<NormRect>? = null,
    /** Yeniden çekilen fotoğrafın kimliği. */
    val replacesPhotoId: String? = null,
    val regionTurns: Int? = null,
)

/** [added], kimliklerin bu çağrıda yazılan kayıtlara ait olduğunu söyler. */
data class Enqueued(
    val ids: List<String>,
    val added: Boolean,
)

interface PhotoIntake {
    /** Süren partiye ekler; kayıtlı [requestKey] yazmadan o kayıtların kimliklerini döner, hepsi silindiyse yeniden ekler. */
    suspend fun enqueueRequest(
        photos: List<NewPhoto>,
        requestKey: String?,
    ): Enqueued

    suspend fun enqueue(
        photos: List<NewPhoto>,
        requestKey: String? = null,
    ): List<String> = enqueueRequest(photos, requestKey).ids

    /** Verilen dosyalardan hiçbir kaydın göstermediklerini siler. */
    suspend fun deleteUnreferenced(files: List<String>)

    /** Başarısız fotoğrafı deneme sayacını sıfırlayıp sıranın sonuna alır. */
    suspend fun retry(photoId: String): Boolean

    /** "Yine de kaydet": yeniden çekim istenen fotoğraf zorla işlenir. */
    suspend fun forceKeep(photoId: String): Boolean

    /** Onaylanan çerçevelerle yeniden işler; taslakları siler. Deftere kayıtlı sorusu varsa false. */
    suspend fun reprocess(
        photoId: String,
        regions: List<NormRect>?,
        regionTurns: Int? = null,
    ): Boolean

    /** Sorusu olmayan ve işlenmeyen fotoğrafı siler. */
    suspend fun discard(photoId: String): Boolean
}

interface PhotoProcessing {
    /** Sıradaki fotoğrafı tek işlemde PROCESSING yapıp döner; aynı fotoğraf iki kez verilmez. */
    suspend fun claimNext(): PhotoEntity?

    suspend fun updateStep(
        photoId: String,
        step: ProcessingStep,
    )

    /** Soruları yazar ve fotoğrafı bitirir. Fotoğraf PROCESSING değilse hiçbir şey yazmaz, boş döner. */
    suspend fun complete(
        photoId: String,
        questions: List<NewQuestion>,
    ): List<String>

    suspend fun markRetake(
        photoId: String,
        reason: RetakeReason,
    )

    /** Deneme hakkı kaldıysa sıraya döner, kalmadıysa FAILED olur. */
    suspend fun fail(photoId: String): PhotoState?

    /** İş dışarıdan durdurulduğunda deneme hakkı harcanmadan sıraya döner. */
    suspend fun release(photoId: String)

    /** Uygulama ölünce PROCESSING kalanları sıraya alır; yalnız hiçbir iş çalışmıyorken çağrılır. */
    suspend fun recoverInterrupted()

    companion object {
        const val MAX_ATTEMPTS = 3
    }
}

interface BatchStatus {
    fun observeCurrent(): Flow<BatchProgress?>

    /** Bitmiş ve henüz bildirilmemiş partiler. */
    suspend fun unnotified(): List<BatchProgress>

    suspend fun markNotified(batchId: String)

    /** Fotoğraf yoksa null. */
    suspend fun get(photoId: String): PhotoEntity?

    fun observePhotos(batchId: String): Flow<List<PhotoEntity>>

    /** Yeniden çekilmesi gereken ya da işlenemeyen fotoğraflar. */
    fun observeProblems(): Flow<List<PhotoEntity>>
}

interface PhotoQueueRepository :
    PhotoIntake,
    PhotoProcessing,
    BatchStatus
