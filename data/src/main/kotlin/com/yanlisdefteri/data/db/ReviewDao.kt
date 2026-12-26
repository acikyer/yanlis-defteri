package com.yanlisdefteri.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
internal interface ReviewDao {
    @Insert
    suspend fun insert(review: ReviewEntity)

    @Query(
        "SELECT * FROM questions WHERE status = 'SAVED' AND nextDueDay IS NOT NULL AND nextDueDay <= :day " +
            "ORDER BY nextDueDay, createdAt, rowid",
    )
    fun observeDue(day: Long): Flow<List<QuestionEntity>>

    @Query("SELECT COUNT(DISTINCT questionId) FROM reviews WHERE day = :day")
    fun observeDoneCount(day: Long): Flow<Int>

    @Query("SELECT * FROM reviews ORDER BY at, id")
    fun observeAll(): Flow<List<ReviewEntity>>
}
