package com.yanlisdefteri.data.review

import com.yanlisdefteri.core.model.ReviewEvent
import com.yanlisdefteri.data.NotebookStore
import com.yanlisdefteri.data.db.QuestionEntity
import com.yanlisdefteri.data.db.ReviewSource
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.time.LocalDate

interface ReviewRepository {
    /** Soru deftere kayıtlı değilse null. */
    suspend fun answer(
        questionId: String,
        solved: Boolean,
        source: ReviewSource,
    ): QuestionEntity?

    /** [today] günü zamanı gelmiş kartlar; en gecikmiş önce. */
    fun observeDue(today: LocalDate): Flow<List<QuestionEntity>>

    /** [day] günü yanıtlanan farklı soru sayısı. */
    fun observeDoneCount(day: LocalDate): Flow<Int>

    /** Bütün yanıtlar, zaman sırasıyla. */
    fun observeEvents(): Flow<List<ReviewEvent>>
}

internal class RoomReviewRepository(
    private val store: NotebookStore,
) : ReviewRepository {
    private val reviews = store.db.reviews()

    override suspend fun answer(
        questionId: String,
        solved: Boolean,
        source: ReviewSource,
    ): QuestionEntity? = store.transaction { store.recordReview(questionId, solved, source) }

    override fun observeDue(today: LocalDate): Flow<List<QuestionEntity>> = reviews.observeDue(today.toEpochDay())

    override fun observeDoneCount(day: LocalDate): Flow<Int> = reviews.observeDoneCount(day.toEpochDay())

    override fun observeEvents(): Flow<List<ReviewEvent>> =
        reviews.observeAll().map { rows ->
            rows.map { ReviewEvent(it.questionId, LocalDate.ofEpochDay(it.day), it.solved) }
        }
}
