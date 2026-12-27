package com.yanlisdefteri.data.db

import androidx.room.Dao
import androidx.room.Insert

@Dao
internal interface RestoreDao {
    @Insert
    suspend fun insertBatches(rows: List<BatchEntity>)

    @Insert
    suspend fun insertPhotos(rows: List<PhotoEntity>)

    @Insert
    suspend fun insertBooks(rows: List<BookEntity>)

    @Insert
    suspend fun insertQuestions(rows: List<QuestionEntity>)

    @Insert
    suspend fun insertQuestionFeatures(rows: List<QuestionFeaturesEntity>)

    @Insert
    suspend fun insertReviews(rows: List<ReviewEntity>)

    @Insert
    suspend fun insertExams(rows: List<ExamEntity>)

    @Insert
    suspend fun insertExamItems(rows: List<ExamItemEntity>)
}
