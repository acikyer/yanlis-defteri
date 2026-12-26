package com.yanlisdefteri.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

/** [finished] = [ready] + [retake] + [failed]; yeniden çekimle değiştirilen fotoğraflar sayılmaz. */
data class BatchProgress(
    val batchId: String,
    val total: Int,
    val finished: Int,
    val ready: Int,
    val retake: Int,
    val failed: Int,
    val questions: Int,
    val finishedAt: Long?,
    val notifiedAt: Long?,
)

private const val PROGRESS =
    "SELECT b.id AS batchId, COUNT(p.id) AS total, " +
        "SUM(p.state IN ('DONE', 'RETAKE', 'FAILED')) AS finished, SUM(p.state = 'DONE') AS ready, " +
        "SUM(p.state = 'RETAKE') AS retake, SUM(p.state = 'FAILED') AS failed, " +
        "(SELECT COUNT(*) FROM questions q JOIN photos o ON o.id = q.photoId WHERE o.batchId = b.id) AS questions, " +
        "b.finishedAt AS finishedAt, b.notifiedAt AS notifiedAt " +
        "FROM batches b JOIN photos p ON p.batchId = b.id " +
        "AND NOT EXISTS (SELECT 1 FROM photos n WHERE n.replacesPhotoId = p.id) "

@Dao
internal interface BatchDao {
    @Insert
    suspend fun insert(batch: BatchEntity)

    @Query("SELECT id FROM batches WHERE finishedAt IS NULL ORDER BY createdAt DESC LIMIT 1")
    suspend fun openBatchId(): String?

    @Query(
        "UPDATE batches SET finishedAt = :at WHERE finishedAt IS NULL AND NOT EXISTS " +
            "(SELECT 1 FROM photos p WHERE p.batchId = batches.id AND p.state IN ('QUEUED', 'PROCESSING'))",
    )
    suspend fun finishIdle(at: Long)

    @Query("DELETE FROM batches WHERE NOT EXISTS (SELECT 1 FROM photos p WHERE p.batchId = batches.id)")
    suspend fun deleteEmpty()

    @Query("UPDATE batches SET notifiedAt = :at WHERE id = :id")
    suspend fun markNotified(
        id: String,
        at: Long,
    )

    @Query(PROGRESS + "GROUP BY b.id ORDER BY b.createdAt DESC, b.rowid DESC LIMIT 1")
    fun observeLatest(): Flow<BatchProgress?>

    @Query(PROGRESS + "WHERE b.finishedAt IS NOT NULL AND b.notifiedAt IS NULL GROUP BY b.id ORDER BY b.createdAt")
    suspend fun unnotified(): List<BatchProgress>
}
