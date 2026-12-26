package com.yanlisdefteri.data.db

import androidx.room.Dao
import androidx.room.Embedded
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Relation
import androidx.room.Transaction
import androidx.room.Update
import com.yanlisdefteri.core.model.Subject
import kotlinx.coroutines.flow.Flow

/** [items] sıra numarasına göre dizili olmayabilir; [ordered] kullanılır. */
data class Exam(
    @Embedded val exam: ExamEntity,
    @Relation(parentColumn = "id", entityColumn = "examId") val items: List<ExamItemEntity>,
) {
    val ordered: List<ExamItemEntity> get() = items.sortedBy { it.position }
}

@Dao
internal interface ExamDao {
    @Insert
    suspend fun insert(exam: ExamEntity)

    @Insert
    suspend fun insertItems(items: List<ExamItemEntity>)

    @Update
    suspend fun update(exam: ExamEntity)

    @Query("UPDATE exam_items SET solved = :solved WHERE examId = :examId AND position = :position")
    suspend fun mark(
        examId: String,
        position: Int,
        solved: Boolean?,
    )

    @Transaction
    @Query("SELECT * FROM exams WHERE id = :id")
    suspend fun get(id: String): Exam?

    @Transaction
    @Query("SELECT * FROM exams WHERE id = :id")
    fun observe(id: String): Flow<Exam?>

    @Transaction
    @Query("SELECT * FROM exams WHERE state != 'DONE' ORDER BY startedAt DESC LIMIT 1")
    fun observeActive(): Flow<Exam?>

    @Query("SELECT * FROM exams WHERE state != 'DONE' ORDER BY startedAt DESC LIMIT 1")
    suspend fun active(): ExamEntity?

    @Query("SELECT * FROM questions WHERE status = 'SAVED' AND subject = :subject")
    suspend fun candidates(subject: Subject): List<QuestionEntity>

    @Query("SELECT COUNT(*) FROM questions WHERE status = 'SAVED' AND subject = :subject")
    fun observeAvailable(subject: Subject): Flow<Int>
}
