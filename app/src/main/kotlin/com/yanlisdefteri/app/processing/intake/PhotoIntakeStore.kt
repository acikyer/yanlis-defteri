package com.yanlisdefteri.app.processing.intake

import com.yanlisdefteri.core.model.Subject
import java.io.File

interface PhotoIntakeStore {
    /** Uygulama klasöründe henüz var olmayan bir fotoğraf yolu verir. */
    suspend fun newPhotoFile(): File

    /** Tek işlemde sıraya yazar; [replacesPhotoId] doluysa eski RETAKE kaydını aynı işlemde siler. */
    suspend fun enqueue(
        files: List<File>,
        subject: Subject?,
        replacesPhotoId: Long?,
    ): List<Long>

    /** RETAKE kaydını forced olarak QUEUED yapar. */
    suspend fun requeueForced(id: Long)

    /** FAILED kaydı deneme sayısını sıfırlayıp QUEUED yapar. */
    suspend fun requeue(id: Long)
}
