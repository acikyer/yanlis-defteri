package com.yanlisdefteri.data.exam

import com.yanlisdefteri.core.model.Subject
import com.yanlisdefteri.data.NotebookStore
import com.yanlisdefteri.data.db.Exam
import com.yanlisdefteri.data.db.ExamEntity
import com.yanlisdefteri.data.db.ExamItemEntity
import com.yanlisdefteri.data.db.ExamState
import com.yanlisdefteri.data.db.QuestionEntity
import com.yanlisdefteri.data.db.ReviewSource
import com.yanlisdefteri.data.review.recordReview
import kotlinx.coroutines.flow.Flow
import java.util.UUID
import kotlin.random.Random

internal class RoomExamRepository(
    private val store: NotebookStore,
    private val random: Random = Random.Default,
) : ExamRepository {
    private val exams = store.db.exams()

    override fun observeAvailableCount(subject: Subject): Flow<Int> = exams.observeAvailable(subject)

    override suspend fun start(
        subject: Subject,
        questionCount: Int,
        durationSeconds: Long,
    ): Exam? {
        require(questionCount > 0 && durationSeconds > 0) { "Soru sayısı ve süre sıfırdan büyük olmalı." }
        return store.transaction {
            val id = exams.active()?.id ?: create(subject, questionCount, durationSeconds)
            id?.let { exams.get(it) }
        }
    }

    override fun observeActive(): Flow<Exam?> = exams.observeActive()

    override fun observe(examId: String): Flow<Exam?> = exams.observe(examId)

    override suspend fun stop(examId: String) =
        store.transaction {
            val exam = exams.get(examId)?.exam?.takeIf { it.state == ExamState.RUNNING }
            exam?.let { exams.update(it.copy(state = ExamState.MARKING)) } ?: Unit
        }

    override suspend fun expire() =
        store.transaction {
            val exam = exams.active()?.takeIf { it.state == ExamState.RUNNING && store.now() >= it.endsAt }
            exam?.let { exams.update(it.copy(state = ExamState.MARKING)) } ?: Unit
        }

    override suspend fun mark(
        examId: String,
        position: Int,
        solved: Boolean?,
    ) = store.transaction {
        expire()
        if (exams.get(examId)?.exam?.state == ExamState.MARKING) exams.mark(examId, position, solved)
    }

    override suspend fun finish(examId: String) =
        store.transaction {
            expire()
            val found = exams.get(examId)?.takeIf { it.exam.state == ExamState.MARKING } ?: return@transaction
            found.ordered.forEach { item ->
                item.solved?.let { store.recordReview(item.questionId, it, ReviewSource.EXAM) }
            }
            exams.update(found.exam.copy(state = ExamState.DONE))
        }

    private suspend fun create(
        subject: Subject,
        questionCount: Int,
        durationSeconds: Long,
    ): String? {
        val chosen = choose(exams.candidates(subject), questionCount)
        if (chosen.isEmpty()) return null
        val now = store.now()
        val exam =
            ExamEntity(
                id = UUID.randomUUID().toString(),
                subject = subject,
                questionCount = chosen.size,
                durationSeconds = durationSeconds,
                startedAt = now,
                endsAt = now + durationSeconds * MILLIS_PER_SECOND,
                state = ExamState.RUNNING,
            )
        exams.insert(exam)
        exams.insertItems(chosen.mapIndexed { index, question -> ExamItemEntity(exam.id, index, question.id) })
        return exam.id
    }

    /** Önce vadesi gelmiş öğrenilmemişler, sonra diğer öğrenilmemişler, en son öğrenilenler. */
    private fun choose(
        candidates: List<QuestionEntity>,
        count: Int,
    ): List<QuestionEntity> {
        val today = store.today()
        return candidates
            .shuffled(random)
            .sortedWith(compareBy<QuestionEntity> { it.learned }.thenByDescending { it.reviewState.isDue(today) })
            .take(count)
    }

    private companion object {
        const val MILLIS_PER_SECOND = 1000L
    }
}
