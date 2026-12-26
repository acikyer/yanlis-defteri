package com.yanlisdefteri.app.ui.tagging

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import androidx.test.platform.app.InstrumentationRegistry
import com.yanlisdefteri.core.model.Subject
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.update
import java.io.File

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
        type = QuestionType.FIGURE,
        difficulty = Difficulty.MEDIUM,
        bookId = 1,
        test = "62",
        questionNumber = "7",
    )

val SAMPLE_INFO =
    QuestionInfo(tags = SAMPLE_TAGS, needsReview = setOf(TagField.DIFFICULTY), taggedByAi = true)

class FakeTaggingGateway(
    initial: QuestionInfo? = SAMPLE_INFO,
) : TaggingGateway {
    val info = MutableStateFlow(initial)
    private val bookList =
        MutableStateFlow(
            listOf(
                BookOption(1, "Matematik soru bankası", Subject.MATH, lastUsed = true),
                BookOption(2, "Yeni nesil deneme", Subject.MATH, lastUsed = false),
                BookOption(3, "Işık fen soru bankası", Subject.SCIENCE, lastUsed = false),
            ),
        )
    override val books: Flow<List<BookOption>> = bookList

    var last: LastBookAndTest? = LastBookAndTest(2, "14")
    val saved = mutableListOf<Pair<QuestionTags, Boolean>>()
    val savedFields = mutableListOf<Set<TagField>>()
    var attachError: Exception? = null
    val attached = mutableListOf<SolutionSource>()
    var removed = 0
    var deleted = 0
    var loadFails = false
    var writeFails = false
    var gate: CompletableDeferred<Unit>? = null

    override fun observe(questionId: Long): Flow<QuestionInfo?> =
        flow {
            check(!loadFails) { "okunamadı" }
            info.collect { emit(it) }
        }

    override fun topics(subject: Subject): List<TopicOption> =
        when (subject) {
            Subject.MATH -> MATH_TOPICS
            Subject.SCIENCE -> SCIENCE_TOPICS
            else -> emptyList()
        }

    override suspend fun addBook(
        name: String,
        subject: Subject?,
    ): Long {
        write()
        val id = bookList.value.size + 1L
        bookList.update { it + BookOption(id, name, subject, lastUsed = false) }
        return id
    }

    override suspend fun lastBookAndTest(): LastBookAndTest? = last

    override suspend fun save(
        questionId: Long,
        tags: QuestionTags,
        touched: Set<TagField>,
        askTeacher: Boolean,
    ) {
        write()
        saved += tags to askTeacher
        savedFields += touched
        if (TagField.BOOK in touched || TagField.TEST in touched) last = LastBookAndTest(tags.bookId, tags.test)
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
        questionId: Long,
        source: SolutionSource,
    ) {
        write()
        attachError?.let { throw it }
        attached += source
        info.update { it?.copy(solutionPath = samplePhoto("solution-${attached.size}")) }
    }

    override suspend fun removeSolution(questionId: Long) {
        write()
        removed++
        info.update { it?.copy(solutionPath = null) }
    }

    override suspend fun delete(questionId: Long) {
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
