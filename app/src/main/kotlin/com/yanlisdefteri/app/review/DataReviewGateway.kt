package com.yanlisdefteri.app.review

import com.yanlisdefteri.core.curriculum.Curriculum
import com.yanlisdefteri.core.model.ReviewEvent
import com.yanlisdefteri.data.DataContainer
import com.yanlisdefteri.data.db.QuestionEntity
import com.yanlisdefteri.data.db.QuestionStatus
import com.yanlisdefteri.data.db.ReviewSource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.withContext
import java.time.Clock
import java.time.Instant
import java.time.LocalDate

class DataReviewGateway(
    private val data: DataContainer,
    private val curriculum: Flow<Curriculum>,
    private val clock: Clock,
    private val noTopic: String,
) : ReviewGateway {
    override suspend fun dueCards(today: LocalDate): List<ReviewCard> =
        withContext(Dispatchers.Default) { toCards(data.reviews.observeDue(today).first()) }

    override suspend fun cards(ids: List<String>): List<ReviewCard> =
        withContext(Dispatchers.Default) {
            toCards(ids.mapNotNull { id -> data.questions.get(id)?.takeIf { it.status == QuestionStatus.SAVED } })
        }

    override suspend fun recordResult(
        questionId: String,
        solved: Boolean,
        today: LocalDate,
    ): Boolean = data.reviews.answer(questionId, solved, ReviewSource.CARD) != null

    override fun progress(today: LocalDate): Flow<ReviewProgress> =
        combine(data.reviews.observeDue(today), data.reviews.observeDoneCount(today)) { due, done ->
            ReviewProgress(due.size, done)
        }.distinctUntilChanged()
            .flowOn(Dispatchers.Default)

    private suspend fun toCards(rows: List<QuestionEntity>): List<ReviewCard> {
        if (rows.isEmpty()) return emptyList()
        val topics = curriculum.first()
        // Olaylar zaman sırasıyla gelir; her soruda son yanıt kalır.
        val last =
            data.reviews
                .observeEvents()
                .first()
                .associateBy(ReviewEvent::entryId)
        return rows.map { toCard(it, topics, last[it.id]) }
    }

    private fun toCard(
        row: QuestionEntity,
        topics: Curriculum,
        last: ReviewEvent?,
    ) = ReviewCard(
        questionId = row.id,
        topicName = row.topicId?.let { topics.topic(it)?.topic?.name } ?: row.subject?.shortName ?: noTopic,
        image = data.files.file(row.imageFile),
        solutionImage = row.solutionFile?.let(data.files::file),
        solutionAddedOn = row.solutionAddedAt?.let { Instant.ofEpochMilli(it).atZone(clock.zone).toLocalDate() },
        lastResult = last?.let { LastResult(it.solved, it.date) },
    )
}
