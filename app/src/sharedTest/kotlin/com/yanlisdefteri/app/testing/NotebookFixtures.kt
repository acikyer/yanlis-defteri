package com.yanlisdefteri.app.testing

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import androidx.test.platform.app.InstrumentationRegistry
import com.yanlisdefteri.app.ui.notebook.NotebookQuestion
import com.yanlisdefteri.app.ui.notebook.NotebookSource
import com.yanlisdefteri.app.ui.notebook.TagPatch
import com.yanlisdefteri.core.curriculum.Curriculum
import com.yanlisdefteri.core.curriculum.CurriculumUnit
import com.yanlisdefteri.core.curriculum.SubjectCurriculum
import com.yanlisdefteri.core.curriculum.Topic
import com.yanlisdefteri.core.model.MistakeReason
import com.yanlisdefteri.core.model.NotebookEntry
import com.yanlisdefteri.core.model.Subject
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.update
import java.io.File
import java.io.IOException
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

/** 25 Aralık 2026 Cuma. */
val TODAY: LocalDate = LocalDate.of(2026, 12, 25)
val TEST_CLOCK: Clock = Clock.fixed(Instant.parse("2026-12-25T09:00:00Z"), ZoneOffset.UTC)

private const val IMAGE_WIDTH = 720

/** Soru metnine benzeyen çizim; gerçek kitap sayfası kullanılmaz. */
fun drawnQuestion(
    name: String,
    height: Int = 400,
): String {
    val directory = InstrumentationRegistry.getInstrumentation().targetContext.cacheDir
    val bitmap = Bitmap.createBitmap(IMAGE_WIDTH, height, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bitmap)
    canvas.drawColor(Color.WHITE)
    val paint =
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK
            textSize = 34f
        }
    canvas.drawText("Bir torbada 4 kırmızı, 6 mavi bilye vardır.", 24f, 60f, paint)
    canvas.drawText("Mavi gelme olasılığı kaçtır?", 24f, 110f, paint)
    canvas.drawText("A) 2/5    B) 1/2    C) 3/5    D) 2/3", 24f, 180f, paint)
    var y = 250f
    var line = 1
    while (y < height - 20) {
        canvas.drawText("$line. ek satır: uzun soru metni devam ediyor.", 24f, y, paint)
        y += 56f
        line++
    }
    val file = File(directory, "$name.png")
    file.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
    return file.absolutePath
}

fun question(
    id: String,
    topic: String?,
    subject: Subject? = Subject.MATH,
    image: String = "/yok/$id.png",
    book: String? = "Soru bankası",
    test: String? = "Test 62",
    reason: MistakeReason? = null,
    addedOn: LocalDate = TODAY,
    nextReviewOn: LocalDate? = TODAY,
    learned: Boolean = false,
    askTeacher: Boolean = false,
) = NotebookQuestion(
    entry = NotebookEntry(id, addedOn, subject, topic, book.orEmpty(), test.orEmpty(), reason, learned),
    imagePath = image,
    topicName = topic,
    nextReviewOn = nextReviewOn,
    askTeacher = askTeacher,
)

private fun subjectTopics(
    subject: Subject,
    vararg names: String,
) = SubjectCurriculum(subject, listOf(CurriculumUnit(subject.name, subject.name, names.map { Topic(it, it) })))

val testCurriculum =
    Curriculum(
        1,
        listOf(
            subjectTopics(Subject.MATH, "Olasılık", "Üslü İfadeler", "Üçgenler"),
            subjectTopics(Subject.SCIENCE, "Basınç"),
            subjectTopics(Subject.TURKISH, "Paragraf"),
        ),
    )

fun sampleQuestions(image: (String) -> String = { "/yok/$it.png" }): List<NotebookQuestion> =
    listOf(
        question("1", "Olasılık", image = image("1"), reason = MistakeReason.CALCULATION, askTeacher = true),
        question("2", "Üçgenler", image = image("2"), nextReviewOn = TODAY.plusDays(1)),
        question(
            "3",
            "Basınç",
            Subject.SCIENCE,
            image = image("3"),
            book = "Yeni nesil deneme",
            test = "Deneme 3",
            reason = MistakeReason.CARELESSNESS,
            addedOn = TODAY.minusDays(2),
            nextReviewOn = TODAY.plusDays(3),
            askTeacher = true,
        ),
        question("4", "Paragraf", Subject.TURKISH, image = image("4"), addedOn = TODAY.minusDays(40), learned = true),
    )

class FakeNotebookSource(
    initial: List<NotebookQuestion> = sampleQuestions(),
) : NotebookSource {
    val data = MutableStateFlow(initial)
    val applied = mutableListOf<Pair<Set<String>, TagPatch>>()
    var failReads = false
    var failWrites = false

    /** Kayıtlar hiç gelmez; yükleniyor hali için. */
    var silent = false

    /** Doluysa yazma tamamlanana kadar bekler. */
    var gate: CompletableDeferred<Unit>? = null

    override val questions: Flow<List<NotebookQuestion>> =
        flow {
            if (failReads) throw IOException("okuma")
            if (silent) awaitCancellation()
            data.collect { emit(it) }
        }

    override val curriculum: Flow<Curriculum> = flowOf(testCurriculum)

    override suspend fun applyTags(
        ids: Set<String>,
        patch: TagPatch,
    ) {
        gate?.await()
        if (failWrites) throw IOException("yazma")
        applied.add(ids to patch)
        data.update { list ->
            list.map { question ->
                if (question.id !in ids) return@map question
                val subject = patch.subject ?: question.subject
                val kept = question.topicId.takeIf { subject == question.subject }
                val topicId = patch.topicId ?: kept
                val entry =
                    question.entry.copy(
                        subject = subject,
                        topicId = topicId,
                        book = patch.bookName ?: question.entry.book,
                        test = patch.testName ?: question.entry.test,
                        mistakeReason = patch.reason ?: question.reason,
                    )
                question.copy(entry = entry, topicName = topicId?.let { testCurriculum.topic(it)?.topic?.name })
            }
        }
    }

    override suspend fun setAskTeacher(
        id: String,
        ask: Boolean,
    ) {
        if (failWrites) throw IOException("yazma")
        data.update { list -> list.map { if (it.id == id) it.copy(askTeacher = ask) else it } }
    }
}
