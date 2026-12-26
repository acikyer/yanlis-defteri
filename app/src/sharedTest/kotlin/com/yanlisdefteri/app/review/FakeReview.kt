package com.yanlisdefteri.app.review

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flow
import java.io.File
import java.io.IOException
import java.time.LocalDate
import java.time.LocalTime

val TEST_DAY: LocalDate = LocalDate.of(2026, 12, 25)

private const val TEXT_SIZE = 34f
private const val LINE_HEIGHT = 56f

fun questionFile(
    name: String,
    vararg lines: String,
): File {
    val file = File(InstrumentationRegistry.getInstrumentation().targetContext.cacheDir, "$name.png")
    val bitmap = Bitmap.createBitmap(640, (LINE_HEIGHT * (lines.size + 1)).toInt(), Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bitmap)
    canvas.drawColor(Color.WHITE)
    val paint =
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK
            textSize = TEXT_SIZE
        }
    lines.forEachIndexed { index, line -> canvas.drawText(line, 8f, LINE_HEIGHT * (index + 1), paint) }
    file.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
    return file
}

private fun solutionFile(id: String) = questionFile("cozum-$id", "4 kırmızı + 6 mavi = 10", "mavi olma = 6/10 = 3/5")

fun reviewCard(
    id: String,
    topic: String = "Konu $id",
    withSolution: Boolean = false,
    lastResult: LastResult? = null,
): ReviewCard =
    ReviewCard(
        questionId = id,
        topicName = topic,
        image =
            questionFile(
                "soru-$id",
                "Bir torbada 4 kırmızı, 6 mavi bilye vardır.",
                "Rastgele çekilen bir bilyenin mavi",
                "olma olasılığı kaçtır?",
                "A) 2/5    B) 1/2    C) 3/5    D) 2/3",
            ),
        solutionImage = if (withSolution) solutionFile(id) else null,
        solutionAddedOn = if (withSolution) TEST_DAY else null,
        lastResult = lastResult,
    )

class FakeReviewGateway(
    cards: List<ReviewCard>,
    var doneToday: Int = 0,
) : ReviewGateway {
    val stored = cards.associateBy { it.questionId }.toMutableMap()
    val due = cards.map { it.questionId }.toMutableList()
    val records = mutableListOf<Pair<String, Boolean>>()
    var failReads = false
    var failWrites = false
    var writeGate: CompletableDeferred<Unit>? = null
    var readGate: CompletableDeferred<Unit>? = null

    override suspend fun dueCards(today: LocalDate): List<ReviewCard> {
        readGate?.await()
        if (failReads) throw IOException("okunamadı")
        return due.mapNotNull(stored::get)
    }

    override suspend fun cards(ids: List<String>): List<ReviewCard> {
        if (failReads) throw IOException("okunamadı")
        return ids.reversed().mapNotNull(stored::get)
    }

    override suspend fun recordResult(
        questionId: String,
        solved: Boolean,
        today: LocalDate,
    ): Boolean {
        writeGate?.await()
        if (failWrites) throw IOException("yazılamadı")
        due -= questionId
        val card = stored[questionId] ?: return false
        records += questionId to solved
        doneToday++
        stored[questionId] = card.copy(lastResult = LastResult(solved, today))
        return true
    }

    override fun progress(today: LocalDate): Flow<ReviewProgress> = flow { emit(ReviewProgress(due.size, doneToday)) }
}

class FakeSettingsGateway(
    initial: ReviewSettings = ReviewSettings(10, true, LocalTime.of(18, 0)),
) : ReviewSettingsGateway {
    override val settings = MutableStateFlow(initial)
    val saves = mutableListOf<ReviewSettings>()
    var failWrites = false
    var writeGate: CompletableDeferred<Unit>? = null

    override suspend fun save(settings: ReviewSettings) {
        writeGate?.await()
        if (failWrites) throw IOException("yazılamadı")
        saves += settings
        this.settings.value = settings
    }
}
