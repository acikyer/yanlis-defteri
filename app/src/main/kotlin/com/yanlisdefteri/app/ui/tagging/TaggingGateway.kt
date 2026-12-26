package com.yanlisdefteri.app.ui.tagging

import com.yanlisdefteri.core.model.Subject
import kotlinx.coroutines.flow.Flow

interface TaggingGateway {
    val books: Flow<List<BookOption>>

    /** Soru yoksa null yayınlar. */
    fun observe(questionId: Long): Flow<QuestionInfo?>

    fun topics(subject: Subject): List<TopicOption>

    suspend fun addBook(
        name: String,
        subject: Subject?,
    ): Long

    suspend fun lastBookAndTest(): LastBookAndTest?

    /** Yalnız [touched] yazılır ve etiket onları sonradan ezmez, derse uymayan konu eklenmez; BOOK/TEST son değeri yeniler. */
    suspend fun save(
        questionId: Long,
        tags: QuestionTags,
        touched: Set<TagField>,
        askTeacher: Boolean,
    )

    /** Galeri Uri'si artık okunamıyorsa SecurityException ya da FileNotFoundException atar. */
    suspend fun attachSolution(
        questionId: Long,
        source: SolutionSource,
    )

    suspend fun removeSolution(questionId: Long)

    suspend fun delete(questionId: Long)
}
