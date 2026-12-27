package com.yanlisdefteri.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
internal interface PhotoDao {
    @Insert
    suspend fun insert(photos: List<PhotoEntity>)

    @Update
    suspend fun update(photo: PhotoEntity)

    @Query("DELETE FROM photos WHERE id = :id")
    suspend fun delete(id: String)

    @Query("SELECT * FROM photos WHERE id = :id")
    suspend fun get(id: String): PhotoEntity?

    @Query("SELECT id FROM photos WHERE requestKey = :key ORDER BY rowid")
    suspend fun idsOfRequest(key: String): List<String>

    @Query("SELECT * FROM photos WHERE state = :state ORDER BY position")
    suspend fun inState(state: PhotoState): List<PhotoEntity>

    @Query("SELECT COALESCE(MAX(position), 0) FROM photos")
    suspend fun lastPosition(): Long

    @Query("SELECT COUNT(*) FROM questions WHERE photoId = :id")
    suspend fun questionCount(id: String): Int

    @Query("SELECT * FROM photos WHERE batchId = :batchId ORDER BY position")
    fun observeBatch(batchId: String): Flow<List<PhotoEntity>>

    @Query(
        "SELECT * FROM photos p WHERE state IN ('RETAKE', 'FAILED') " +
            "AND NOT EXISTS (SELECT 1 FROM photos n WHERE n.replacesPhotoId = p.id) ORDER BY position",
    )
    fun observeProblems(): Flow<List<PhotoEntity>>
}
