package com.yanlisdefteri.data.db

import androidx.room.Dao
import androidx.room.Query
import com.yanlisdefteri.core.model.MistakeReason
import com.yanlisdefteri.core.model.Subject
import kotlinx.coroutines.flow.Flow

internal data class HashRow(
    val id: String,
    val contentHash: ByteArray,
    val saved: Boolean,
)

internal data class EntryRow(
    val id: String,
    val createdAt: Long,
    val subject: Subject?,
    val topicId: String?,
    val book: String?,
    val testName: String?,
    val mistakeReason: MistakeReason?,
    val streak: Int,
)

internal data class TestNameRow(
    val id: String,
    val testName: String,
)

@Dao
internal interface QuestionListDao {
    @Query("SELECT * FROM questions WHERE status = :status ORDER BY createdAt DESC, rowid DESC")
    fun observeByStatus(status: QuestionStatus): Flow<List<QuestionEntity>>

    @Query(
        "SELECT q.* FROM questions q JOIN photos p ON p.id = q.photoId " +
            "WHERE p.batchId = :batchId ORDER BY p.position, q.rowid",
    )
    fun observeBatch(batchId: String): Flow<List<QuestionEntity>>

    @Query("SELECT * FROM questions WHERE tagState = 'PENDING' ORDER BY createdAt, rowid")
    fun observePendingTags(): Flow<List<QuestionEntity>>

    @Query("SELECT * FROM questions WHERE askTeacher = 1 AND status = 'SAVED' ORDER BY createdAt DESC, rowid DESC")
    fun observeTeacherList(): Flow<List<QuestionEntity>>

    @Query("SELECT id, testName FROM questions WHERE bookId IS :bookId AND testName IS NOT NULL ORDER BY rowid")
    suspend fun testNames(bookId: String?): List<TestNameRow>

    // Taslaklar birbirini karşılıklı işaretlemesin diye yalnız daha önce eklenmiş olanlar adaydır.
    @Query(
        "SELECT q.id, q.contentHash, q.status = 'SAVED' AS saved FROM questions q " +
            "JOIN questions target ON target.id = :questionId AND q.photoId != target.photoId " +
            "WHERE q.status = 'SAVED' OR q.rowid < target.rowid ORDER BY q.createdAt, q.rowid",
    )
    suspend fun duplicateCandidates(questionId: String): List<HashRow>

    @Query(
        "SELECT q.id, q.createdAt, q.subject, q.topicId, b.name AS book, q.testName, q.mistakeReason, q.streak " +
            "FROM questions q LEFT JOIN books b ON b.id = q.bookId WHERE q.status = 'SAVED' " +
            "ORDER BY q.createdAt DESC, q.rowid DESC",
    )
    fun observeEntries(): Flow<List<EntryRow>>
}
