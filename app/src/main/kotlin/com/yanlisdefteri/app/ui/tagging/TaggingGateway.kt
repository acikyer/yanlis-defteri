package com.yanlisdefteri.app.ui.tagging

import com.yanlisdefteri.core.model.Subject
import kotlinx.coroutines.flow.Flow

interface TaggingGateway {
    val books: Flow<List<BookOption>>

    val topics: Flow<Map<Subject, List<TopicOption>>>

    /** Soru yoksa null yayınlar. */
    fun observe(questionId: String): Flow<QuestionInfo?>

    suspend fun addBook(
        name: String,
        subject: Subject?,
    ): String

    suspend fun lastBookAndTest(): LastBookAndTest?

    /** Yalnız [touched] yazılır ve etiket onları sonradan ezmez, derse uymayan konu eklenmez; BOOK/TEST son değeri yeniler. */
    suspend fun save(
        questionId: String,
        tags: QuestionTags,
        touched: Set<InfoField>,
        askTeacher: Boolean,
    )

    /** Kayıp kamera dosyası, çözüm [solutionBefore] yolundan değişmemişse MissingPhotoException; bozuk görsel BrokenImage. */
    suspend fun attachSolution(
        questionId: String,
        source: SolutionSource,
        solutionBefore: String?,
    )

    suspend fun removeSolution(questionId: String)

    suspend fun delete(questionId: String)
}
