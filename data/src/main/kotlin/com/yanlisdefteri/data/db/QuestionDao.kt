package com.yanlisdefteri.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
internal interface QuestionDao {
    @Insert
    suspend fun insert(questions: List<QuestionEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun putFeatures(features: List<QuestionFeaturesEntity>)

    @Query("SELECT * FROM question_features WHERE questionId IN (:questionIds)")
    suspend fun featuresOf(questionIds: List<String>): List<QuestionFeaturesEntity>

    @Update
    suspend fun update(question: QuestionEntity)

    @Query("DELETE FROM questions WHERE id = :id")
    suspend fun delete(id: String)

    @Query("SELECT * FROM questions WHERE id = :id")
    suspend fun get(id: String): QuestionEntity?

    @Query("SELECT * FROM questions WHERE id = :id")
    fun observe(id: String): Flow<QuestionEntity?>

    @Query("SELECT * FROM questions WHERE photoId = :photoId")
    suspend fun ofPhoto(photoId: String): List<QuestionEntity>
}
