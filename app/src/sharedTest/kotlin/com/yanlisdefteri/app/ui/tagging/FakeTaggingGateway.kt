package com.yanlisdefteri.app.ui.tagging

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import androidx.test.platform.app.InstrumentationRegistry
import com.yanlisdefteri.core.model.Difficulty
import com.yanlisdefteri.core.model.QuestionKind
import com.yanlisdefteri.core.model.Subject
import java.io.File
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.update

val MATH_TOPICS =
    listOf(
        TopicOption("carpan", "Çarpanlar ve Katlar", "Sayılar"),
        TopicOption("uslu", "Üslü İfadeler", "Sayılar"),
        TopicOption("kare", "Kareköklü İfadeler", "Sayılar"),
        TopicOption("veri", "Veri Analizi", "Veri"),
        TopicOption("olasilik", "Basit Olayların Olasılığı", "Veri"),
        TopicOption("ucgen", "Üçgenler", "Geometri"),
    )

val SCIENCE_TOPICS = listOf(TopicOption("basinc", "Basınç", null))

val SAMPLE_TAGS =
    QuestionTags(
        subject = Subject.MATH,
        topicId = "ucgen",
        type = QuestionKind.FIGURE,
        difficulty = Difficulty.MEDIUM,
        bookId = "b1",
        test = "62",
        questionNumber = "7",
    )

val SAMPLE_INFO =
    QuestionInfo(tags = SAMPLE_TAGS, needsReview = setOf(InfoField.DIFFICULTY), taggedByAi = true)

class FakeTaggingGateway(
    initial: QuestionInfo? = SAMPLE_INFO,
) : TaggingGateway {
    val info = MutableStateFlow(initial)
    private val bookList =
        MutableStateFlow(
            listOf(
                BookOption("b1", "Matematik soru bankası", Subject.MATH, lastUsed = true),
                BookOption("b2", "Yeni nesil deneme", Subject.MATH, lastUsed = false, colorIndex = 1),
                BookOption("b3", "Işık fen soru bankası", Subject.SCIENCE, lastUsed = false, colorIndex = 2),
            ),
        )
    override val books: Flow<List<BookOption>> = bookList

    override val topics: Flow<Map<Subject, List<TopicOption>>> =
        flowOf(mapOf(Subject.MATH to MATH_TOPICS, Subject.SCIENCE to SCIENCE_TOPICS))

    var last: LastBookAndTest? = LastBookAndTest("b2", "14")
    val saved = mutableListOf<Pair<QuestionTags, Boolean>>()
    val savedFields = mutableListOf<Set<InfoField>>()
    var attachError: Exception? = null
    val attached = mutableListOf<SolutionSource>()
    var removed = 0
    var deleted = 0
    var loadFails = false
    var writeFails = false
    var gate: CompletableDeferred<Unit>? = null
    val missingFiles = mutableSetOf<String>()

    override fun observe(questionId: String): Flow<QuestionInfo?> =
        flow {
            check(!loadFails) { "okunamadı" }
            info.collect { emit(it) }
        }

    override suspend fun addBook(
        name: String,
        subject: Subject?,
    ): String {
        write()
        val id = "b${bookList.value.size + 1}"
        bookList.update { it + BookOption(id, name, subject, lastUsed = false) }
        return id
    }

    override suspend fun lastBookAndTest(): LastBookAndTest? = last

    override suspend fun save(
        questionId: String,
        tags: QuestionTags,
        touched: Set<InfoField>,
        askTeacher: Boolean,
    ) {
        write()
        saved += tags to askTeacher
        savedFields += touched
        if (InfoField.BOOK in touched || InfoField.TEST in touched) last = LastBookAndTest(tags.bookId, tags.test)
        info.update {
            it?.copy(
                tags = TagEdits(touched, tags).applyTo(it.tags),
                askTeacher = askTeacher,
                needsReview = it.needsReview - touched,
                isNew = false,
            )
        }
    }

    override suspend fun attachSolution(
        questionId: String,
        source: SolutionSource,
        solutionBefore: String?,
    ) {
        write()
        attachError?.let { throw it }
        if (source is SolutionSource.CameraFile && source.path in missingFiles) {
            val current = info.value?.solutionPath
            if (current == null || current == solutionBefore) throw MissingPhotoException()
            return
        }
        attached += source
        info.update { it?.copy(solutionPath = samplePhoto("solution-${attached.size}")) }
    }

    override suspend fun removeSolution(questionId: String) {
        write()
        removed++
        info.update { it?.copy(solutionPath = null) }
    }

    override suspend fun delete(questionId: String) {
        write()
        deleted++
        info.value = null
    }

    private suspend fun write() {
        gate?.await()
        check(!writeFails) { "yazılamadı" }
    }
}

/** Kodla çizilen örnek fotoğraf. */
fun samplePhoto(name: String): String {
    val bitmap = Bitmap.createBitmap(400, 360, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bitmap)
    canvas.drawColor(Color.WHITE)
    val paint = Paint().apply { color = Color.BLACK }
    paint.textSize = 28f
    canvas.drawText("Bir merdiven duvara", 24f, 60f, paint)
    canvas.drawText("yaslanmıştır.", 24f, 96f, paint)
    paint.strokeWidth = 8f
    canvas.drawLine(80f, 320f, 220f, 130f, paint)
    canvas.drawLine(220f, 130f, 220f, 320f, paint)
    canvas.drawLine(60f, 320f, 340f, 320f, paint)
    val file = File(InstrumentationRegistry.getInstrumentation().targetContext.cacheDir, "$name.png")
    file.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
    return file.absolutePath
}
