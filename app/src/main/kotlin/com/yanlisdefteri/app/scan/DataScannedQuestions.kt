package com.yanlisdefteri.app.scan

import com.yanlisdefteri.app.paper.QuestionTexts
import com.yanlisdefteri.app.paper.questionTitle
import com.yanlisdefteri.core.curriculum.Curriculum
import com.yanlisdefteri.data.DataContainer
import com.yanlisdefteri.data.db.QuestionStatus
import com.yanlisdefteri.data.db.ReviewSource
import kotlinx.coroutines.flow.Flow
import java.time.Clock
import java.time.Instant
import java.time.LocalDate

private class DataScannedQuestions(
    private val data: DataContainer,
    private val clock: Clock,
    private val curriculum: Flow<Curriculum>,
) : ScannedQuestions {
    override suspend fun find(id: String): ScannedQuestion? {
        val question = data.questions.get(id)?.takeIf { it.status == QuestionStatus.SAVED } ?: return null
        val texts = QuestionTexts.load(data.books, curriculum)
        return ScannedQuestion(
            id = question.id,
            title = questionTitle(texts.topic(question), question.subject),
            source = texts.source(question),
            addedOn = LocalDate.from(Instant.ofEpochMilli(question.createdAt).atZone(clock.zone)),
            image = data.files.file(question.imageFile),
        )
    }

    override suspend fun record(
        id: String,
        solved: Boolean,
    ): Boolean = data.reviews.answer(id, solved, ReviewSource.QR) != null
}

/** Karekod ekranının gerçek bağımlılığı. */
fun scanDependencies(
    data: DataContainer,
    clock: Clock,
    curriculum: Flow<Curriculum>,
): ScannedQuestions = DataScannedQuestions(data, clock, curriculum)
