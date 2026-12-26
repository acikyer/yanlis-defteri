package com.yanlisdefteri.app.exam

import com.yanlisdefteri.core.model.Subject
import kotlinx.coroutines.flow.Flow
import java.io.File
import java.time.LocalDate

data class ExamQuestion(
    val questionId: Long,
    val topicName: String,
    val image: File,
    val learned: Boolean,
)

interface ExamGateway {
    fun savedCounts(): Flow<Map<Subject, Int>>

    suspend fun candidates(subject: Subject): List<ExamQuestion>

    /** Silinmiş sorular listede gelmez. */
    suspend fun questions(ids: List<Long>): List<ExamQuestion>

    /** Tek veritabanı işlemi; aynı examId ikinci kez gelirse hiçbir şey değişmez. */
    suspend fun recordResults(
        examId: String,
        results: Map<Long, Boolean>,
        today: LocalDate,
    )
}
