package com.yanlisdefteri.app.paper

import com.yanlisdefteri.core.curriculum.Curriculum
import com.yanlisdefteri.data.book.BookRepository
import com.yanlisdefteri.data.db.QuestionEntity
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first

/** Kayıtlı sorunun konu adı ve kaynak satırı; kâğıt ile karekod sonucu aynı metni gösterir. */
class QuestionTexts private constructor(
    private val curriculum: Curriculum,
    private val books: Map<String, String>,
) {
    fun topic(question: QuestionEntity): String? = question.topicId?.let { curriculum.topic(it)?.topic?.name }

    fun source(question: QuestionEntity): String =
        listOfNotNull(
            question.bookId?.let(books::get),
            question.testName,
            question.questionNo?.let { "soru $it" },
        ).filter { it.isNotBlank() }.joinToString(", ")

    companion object {
        suspend fun load(
            books: BookRepository,
            curriculum: Flow<Curriculum>,
        ) = QuestionTexts(curriculum.first(), books.observe().first().associate { it.id to it.name })
    }
}
