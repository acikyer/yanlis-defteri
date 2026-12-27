package com.yanlisdefteri.data.db

import androidx.room.Dao
import androidx.room.Query

/** Yedek alma ve yetim dosya temizliği için tüm tabloları okur. */
@Dao
internal interface ArchiveDao {
    @Query("SELECT * FROM batches ORDER BY rowid")
    suspend fun batches(): List<BatchEntity>

    @Query("SELECT * FROM photos ORDER BY rowid")
    suspend fun photos(): List<PhotoEntity>

    @Query("SELECT * FROM books ORDER BY rowid")
    suspend fun books(): List<BookEntity>

    @Query("SELECT * FROM questions ORDER BY rowid")
    suspend fun questions(): List<QuestionEntity>

    @Query("SELECT * FROM question_features ORDER BY rowid")
    suspend fun questionFeatures(): List<QuestionFeaturesEntity>

    @Query("SELECT * FROM reviews ORDER BY rowid")
    suspend fun reviews(): List<ReviewEntity>

    @Query("SELECT * FROM exams ORDER BY rowid")
    suspend fun exams(): List<ExamEntity>

    @Query("SELECT * FROM exam_items ORDER BY rowid")
    suspend fun examItems(): List<ExamItemEntity>

    @Query(
        "SELECT originalFile FROM photos UNION SELECT imageFile FROM questions " +
            "UNION SELECT thumbFile FROM questions " +
            "UNION SELECT solutionFile FROM questions WHERE solutionFile IS NOT NULL",
    )
    suspend fun referencedFiles(): List<String>
}
