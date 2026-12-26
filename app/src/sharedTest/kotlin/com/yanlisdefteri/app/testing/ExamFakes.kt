package com.yanlisdefteri.app.testing

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.test.platform.app.InstrumentationRegistry
import com.yanlisdefteri.app.exam.ExamGateway
import com.yanlisdefteri.app.exam.ExamQuestion
import com.yanlisdefteri.app.exam.ExamStore
import com.yanlisdefteri.app.ui.components.LocalImageDispatcher
import com.yanlisdefteri.core.model.Subject
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import java.io.File
import java.io.IOException
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset

private val TOPICS = listOf("Olasılık", "Üçgenler", "Özdeşlikler", "Üslü İfadeler", "Veri Analizi")

/** 2026-12-26 12:00 UTC */
const val TEST_NOW = 1_798_286_400_000L

class TestClock(
    var now: Long = TEST_NOW,
) : Clock() {
    override fun getZone(): ZoneId = ZoneOffset.UTC

    override fun withZone(zone: ZoneId): Clock = this

    override fun instant(): Instant = Instant.ofEpochMilli(now)

    fun advanceSeconds(seconds: Long) {
        now += seconds * 1000
    }
}

fun testDirectory(name: String): File {
    val directory = File(InstrumentationRegistry.getInstrumentation().targetContext.cacheDir, "$name-${System.nanoTime()}")
    check(directory.mkdirs()) { "Test klasörü açılamadı: $directory" }
    return directory
}

fun questionImage(number: Int): File {
    val bitmap = Bitmap.createBitmap(600, 400, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bitmap)
    val paint =
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK
            textSize = 40f
        }
    canvas.drawColor(Color.WHITE)
    canvas.drawText("Bir torbada $number kırmızı bilye vardır.", 20f, 70f, paint)
    canvas.drawText("Mavi çekme olasılığı kaçtır?", 20f, 130f, paint)
    canvas.drawText("A) 1/2    B) 1/3    C) 2/5    D) 3/5", 20f, 330f, paint)
    val file = File(testDirectory("soru"), "$number.png")
    file.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
    return file
}

fun examQuestions(
    count: Int,
    image: File = File("/yok/yok.png"),
    learned: (Long) -> Boolean = { false },
): List<ExamQuestion> =
    (1L..count).map { ExamQuestion(it, TOPICS[((it - 1) % TOPICS.size).toInt()], image, learned(it)) }

class FakeExamGateway(
    bySubject: Map<Subject, List<ExamQuestion>> = mapOf(Subject.MATH to examQuestions(21)),
) : ExamGateway {
    val data = MutableStateFlow(bySubject)
    val recorded = mutableListOf<Triple<String, Map<Long, Boolean>, LocalDate>>()
    var countsFailure: IOException? = null
    var candidatesFailure: IOException? = null
    var questionsFailure: IOException? = null
    var recordFailure: IOException? = null
    var candidatesGone = false
    var candidatesGate: CompletableDeferred<Unit>? = null
    var recordGate: CompletableDeferred<Unit>? = null
    var candidateCalls = 0
    var recordCalls = 0

    override fun savedCounts(): Flow<Map<Subject, Int>> =
        flow {
            countsFailure?.let { throw it }
            data.map { all -> all.mapValues { it.value.size } }.collect { emit(it) }
        }

    override suspend fun candidates(subject: Subject): List<ExamQuestion> {
        candidateCalls++
        candidatesGate?.await()
        candidatesFailure?.let { throw it }
        return if (candidatesGone) emptyList() else data.value[subject].orEmpty()
    }

    override suspend fun questions(ids: List<Long>): List<ExamQuestion> {
        questionsFailure?.let { throw it }
        val all = data.value.values.flatten()
        return all.filter { it.questionId in ids }
    }

    override suspend fun recordResults(
        examId: String,
        results: Map<Long, Boolean>,
        today: LocalDate,
    ) {
        recordCalls++
        recordGate?.await()
        recordFailure?.let { throw it }
        if (recorded.none { it.first == examId }) recorded.add(Triple(examId, results, today))
    }
}

/** Görsel arka planda çözülürse Robolectric yerel kitaplığı test dışı iş parçacığında yükleyip çöküyor. */
@Composable
fun InlineImages(content: @Composable () -> Unit) {
    CompositionLocalProvider(LocalImageDispatcher provides Dispatchers.Unconfined, content = content)
}

fun testStore(directory: File = testDirectory("deneme")) = ExamStore(directory)
