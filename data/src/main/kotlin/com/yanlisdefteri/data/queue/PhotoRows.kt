package com.yanlisdefteri.data.queue

import com.yanlisdefteri.data.NotebookStore
import com.yanlisdefteri.data.db.BatchEntity
import com.yanlisdefteri.data.db.PhotoEntity
import java.util.UUID

/** Aşağıdaki işlevlerin hepsi açık bir veritabanı işleminin içinden çağrılır. */
internal suspend fun NotebookStore.openBatch(): String =
    db.batches().openBatchId() ?: UUID.randomUUID().toString().also { db.batches().insert(BatchEntity(it, now())) }

/** Sorusu kalmayan fotoğrafı siler; silinmesi gereken dosyaları döner. */
internal suspend fun NotebookStore.removePhotoIfUnused(photo: PhotoEntity): List<String> {
    if (db.photos().questionCount(photo.id) > 0) return emptyList()
    db.photos().delete(photo.id)
    return listOf(photo.originalFile) - db.archive().referencedFiles().toSet()
}

internal suspend fun NotebookStore.settleBatches() {
    db.batches().deleteEmpty()
    db.batches().finishIdle(now())
}
