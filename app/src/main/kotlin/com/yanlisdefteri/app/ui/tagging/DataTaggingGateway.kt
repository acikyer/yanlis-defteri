package com.yanlisdefteri.app.ui.tagging

import android.content.ContentResolver
import android.content.SharedPreferences
import android.util.Log
import com.yanlisdefteri.app.processing.LabelProblem
import com.yanlisdefteri.app.ui.results.openDuplicateId
import com.yanlisdefteri.core.curriculum.Curriculum
import com.yanlisdefteri.core.model.Subject
import com.yanlisdefteri.data.book.BookRepository
import com.yanlisdefteri.data.book.BookSave
import com.yanlisdefteri.data.db.QuestionEntity
import com.yanlisdefteri.data.db.QuestionStatus
import com.yanlisdefteri.data.files.FileStore
import com.yanlisdefteri.data.files.StoreFolder
import com.yanlisdefteri.data.question.QuestionRepository
import com.yanlisdefteri.data.settings.SettingsRepository
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import java.io.File

private const val LOG_TAG = "Tagging"

@Suppress("LongParameterList")
class DataTaggingGateway(
    private val questions: QuestionRepository,
    private val bookRepository: BookRepository,
    private val settings: SettingsRepository,
    private val files: FileStore,
    private val resolver: ContentResolver,
    curriculum: Flow<Curriculum>,
    savedDraftPreferences: SharedPreferences,
    private val labelProblem: Flow<LabelProblem?>,
    private val io: CoroutineDispatcher = Dispatchers.IO,
) : TaggingGateway {
    private val savedDrafts = SavedDrafts(savedDraftPreferences, io)
    private val lastBookId =
        settings.settings.map { it.preferences.lastBookId }.distinctUntilChanged()

    override val books: Flow<List<BookOption>> =
        combine(bookRepository.observe(), lastBookId) { books, last ->
            books.map { BookOption(it.id, it.name, it.subject, it.id == last, it.colorIndex) }
        }.flowOn(io)

    override val topics: Flow<Map<Subject, List<TopicOption>>> = curriculum.map(::topicOptions).flowOn(io)

    @OptIn(ExperimentalCoroutinesApi::class)
    override fun observe(questionId: String): Flow<QuestionInfo?> =
        questions
            .observe(questionId)
            .flatMapLatest { question ->
                combine(savedDrafts.changes, questions.twinInNotebook(question), labelProblem) { _, twin, problem ->
                    question
                        ?.toInfo(files, question.id in savedDrafts, twin)
                        ?.let { it.copy(labelProblem = problem.takeIf { _ -> it.labelPending }) }
                }
            }.distinctUntilChanged()
            .flowOn(io)

    override suspend fun addBook(
        name: String,
        subject: Subject?,
    ): String =
        when (val result = bookRepository.add(name, subject)) {
            is BookSave.Saved -> result.book.id
            is BookSave.NameTaken -> result.existing.id
            BookSave.NotFound -> error("Kitap eklenemedi")
        }

    override suspend fun lastBookAndTest(): LastBookAndTest? =
        withContext(io) {
            val preferences = settings.settings.first().preferences
            val bookId = existingBook(preferences.lastBookId)
            val test = preferences.lastTestName.orEmpty()
            if (bookId == null && test.isBlank()) null else LastBookAndTest(bookId, test)
        }

    override suspend fun save(
        questionId: String,
        tags: QuestionTags,
        touched: Set<InfoField>,
        askTeacher: Boolean,
    ) {
        val bookId = existingBook(tags.bookId)
        // Önce tercih yazılır: soru yazıldıktan sonra hazır gelen kitap artık "dokunulmuş" sayılmaz.
        if (InfoField.BOOK in touched || InfoField.TEST in touched) {
            settings.updatePreferences { it.copy(lastBookId = bookId, lastTestName = tags.test.ifBlank { null }) }
        }
        if (touched.isNotEmpty()) {
            val written = questions.update(listOf(questionId), tags.copy(bookId = bookId).toPatch(touched))
            check(written) { "Etiketler yazılamadı" }
        }
        val stored = checkNotNull(questions.get(questionId)) { "Soru bulunamadı" }
        if (stored.askTeacher != askTeacher) questions.setAskTeacher(questionId, askTeacher)
        if (stored.status == QuestionStatus.DRAFT) savedDrafts.add(questionId)
    }

    override suspend fun attachSolution(
        questionId: String,
        source: SolutionSource,
        solutionBefore: String?,
    ) = withContext(io) {
        if (source is SolutionSource.CameraFile && !File(source.path).exists()) {
            // Önceki ekleme bitip dosya silindikten sonra süreç ölmüş olabilir.
            val current = questions.get(questionId)?.solutionFile?.let { files.file(it).path }
            if (current == null || current == solutionBefore) throw MissingPhotoException()
            return@withContext
        }
        val bitmap = readSolutionImage(source, resolver)
        val path = files.write(StoreFolder.SOLUTIONS, "jpg") { writeJpeg(bitmap, it) }
        // Kayıt ile dosya birbirinden kopmasın diye bu adım iptalle yarıda kalmaz.
        val attached = withContext(NonCancellable) { link(questionId, path) }
        if (attached && source is SolutionSource.CameraFile) deleteCapture(File(source.path))
    }

    override suspend fun removeSolution(questionId: String) {
        questions.setSolution(questionId, null)
    }

    override suspend fun delete(questionId: String) {
        questions.delete(listOf(questionId))
        savedDrafts.remove(questionId)
    }

    private suspend fun link(
        questionId: String,
        path: String,
    ): Boolean {
        var attached = false
        try {
            attached = questions.setSolution(questionId, path)
        } finally {
            // Eski dosya silinirken hata çıkarsa yeni yol kayda geçmiş olabilir.
            if (!attached && questions.get(questionId)?.solutionFile != path) files.delete(listOf(path))
        }
        return attached
    }

    private fun deleteCapture(file: File) {
        if (file.exists() && !file.delete()) Log.w(LOG_TAG, "Kamera dosyası silinemedi")
    }

    /** Silinmiş kitaba bağlanmak veritabanında hata verir. */
    private suspend fun existingBook(bookId: String?): String? =
        bookId?.takeIf { id -> bookRepository.observe().first().any { it.id == id } }
}

private fun QuestionRepository.twinInNotebook(question: QuestionEntity?): Flow<Boolean> {
    val twinId = question?.openDuplicateId(QuestionStatus.SAVED) ?: return flowOf(false)
    return observe(twinId).map { it?.status == QuestionStatus.SAVED }
}

private fun topicOptions(curriculum: Curriculum): Map<Subject, List<TopicOption>> =
    curriculum.subjects.associate { subject ->
        subject.subject to
            subject.units.flatMap { unit -> unit.topics.map { TopicOption(it.id, it.name, unit.name) } }
    }
