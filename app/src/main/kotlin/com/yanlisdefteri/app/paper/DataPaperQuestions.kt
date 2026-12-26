package com.yanlisdefteri.app.paper

import com.yanlisdefteri.core.curriculum.Curriculum
import com.yanlisdefteri.data.book.BookRepository
import com.yanlisdefteri.data.db.QuestionStatus
import com.yanlisdefteri.data.files.FileStore
import com.yanlisdefteri.data.question.QuestionRepository
import kotlinx.coroutines.flow.Flow

class DataPaperQuestions(
    private val questions: QuestionRepository,
    private val books: BookRepository,
    private val files: FileStore,
    private val curriculum: Flow<Curriculum>,
) : PaperQuestions {
    override suspend fun byIds(ids: List<String>): List<PaperQuestion> {
        if (ids.isEmpty()) return emptyList()
        val texts = QuestionTexts.load(books, curriculum)
        return ids.mapNotNull { questions.get(it) }.filter { it.status == QuestionStatus.SAVED }.map {
            PaperQuestion(
                id = it.id,
                subject = it.subject,
                topicName = texts.topic(it),
                source = texts.source(it),
                image = files.file(it.imageFile),
                widthPx = it.widthPx,
                heightPx = it.heightPx,
                textHeightPx = it.textHeightPx,
                lowQuality = it.lowQuality,
            )
        }
    }
}
