package com.yanlisdefteri.app.testing.seed

import android.graphics.Bitmap
import com.yanlisdefteri.app.testing.samples.SampleEntry
import com.yanlisdefteri.app.testing.samples.SampleImages
import com.yanlisdefteri.app.testing.samples.SamplePage
import com.yanlisdefteri.core.edit.EditRecipe
import com.yanlisdefteri.core.model.Difficulty
import com.yanlisdefteri.core.model.QuestionKind
import com.yanlisdefteri.core.review.ReviewSchedule
import com.yanlisdefteri.data.DataContainer
import com.yanlisdefteri.data.book.BookSave
import com.yanlisdefteri.data.db.PhotoSource
import com.yanlisdefteri.data.db.QuestionStatus
import com.yanlisdefteri.data.db.ReviewSource
import com.yanlisdefteri.data.files.StoreFolder
import com.yanlisdefteri.data.question.AiTags
import com.yanlisdefteri.data.question.Change
import com.yanlisdefteri.data.question.NewQuestion
import com.yanlisdefteri.data.question.QuestionImage
import com.yanlisdefteri.data.question.QuestionPatch
import com.yanlisdefteri.data.queue.NewPhoto
import kotlinx.coroutines.flow.first
import java.io.ByteArrayOutputStream
import java.time.LocalDate

private const val IMAGE_WIDTH = 600
private const val IMAGE_HEIGHT = 800
private const val DPI = 300
private const val TEXT_HEIGHT = 30.0

/** Sayfa türü başına tek görsel üretilir; her soru kendi kopyasını alır. */
private val images = mutableMapOf<SamplePage, ByteArray>()
private val pages = listOf(SamplePage.CLEAN, SamplePage.THREE_QUESTIONS, SamplePage.SHADOW)

private fun imageBytes(page: SamplePage): ByteArray =
    images.getOrPut(page) {
        val full = SampleImages.bitmap(page)
        val small = Bitmap.createScaledBitmap(full, IMAGE_WIDTH, IMAGE_HEIGHT, true)
        full.recycle()
        val output = ByteArrayOutputStream()
        check(small.compress(Bitmap.CompressFormat.PNG, 100, output)) { "Örnek görsel yazılamadı: $page" }
        small.recycle()
        output.toByteArray()
    }

/** Örnek soruları gerçek depolardan geçirerek yazar. */
class SampleSeeder(
    private val data: DataContainer,
    private val clock: ShiftedClock,
) {
    /** Defterde ne varsa siler. */
    suspend fun clear() {
        val questions = QuestionStatus.entries.flatMap { data.questions.observeByStatus(it).first() }
        data.questions.delete(questions.map { it.id })
        data.books
            .observe()
            .first()
            .forEach { data.books.delete(it.id) }
    }

    /** Örnek numarasından soru kimliğine eşleme döner. */
    suspend fun seed(entries: List<SampleEntry>): Map<Int, String> {
        val today = LocalDate.now(clock)
        // En eski önce yazılır ki son kullanılan kitap en yeni sorununki olsun.
        return entries.sortedBy { it.addedOn }.associate { entry ->
            val id = if (entry.addedOn == today) add(entry) else clock.on(entry.addedOn) { add(entry) }
            review(entry, id, today)
            entry.id to id
        }
    }

    private suspend fun add(entry: SampleEntry): String {
        val original = data.files.write(StoreFolder.ORIGINALS, "jpg") { it.write(1) }
        data.photoQueue.enqueue(listOf(NewPhoto(original, PhotoSource.CAMERA)))
        val photo = checkNotNull(data.photoQueue.claimNext())
        val tags =
            AiTags(
                subject = entry.subject,
                topicId = SampleTags.topicId(entry.topic),
                kind = QuestionKind.TEXT,
                difficulty = Difficulty.MEDIUM,
                questionNo = entry.questionNo,
            )
        val id = data.photoQueue.complete(photo.id, listOf(NewQuestion(image(entry), tags, saved = true))).single()
        val patch =
            QuestionPatch(
                bookId = Change(bookId(entry.book)),
                testName = Change("Test ${entry.test}"),
                mistakeReason = Change(SampleTags.reason(entry.reason)),
            )
        check(data.questions.update(listOf(id), patch)) { "Örnek soru etiketlenemedi: ${entry.id}" }
        if (entry.askTeacher) data.questions.setAskTeacher(id, true)
        return id
    }

    private fun image(entry: SampleEntry): QuestionImage {
        val bytes = imageBytes(pages[entry.id % pages.size])
        return QuestionImage(
            recipe = EditRecipe(),
            imageFile = data.files.write(StoreFolder.QUESTIONS, "png") { it.write(bytes) },
            thumbFile = data.files.write(StoreFolder.THUMBS, "png") { it.write(bytes) },
            widthPx = IMAGE_WIDTH,
            heightPx = IMAGE_HEIGHT,
            textHeightPx = TEXT_HEIGHT,
            sourceDpi = DPI,
            hasColor = false,
            lowQuality = false,
            contentHash = "örnek ${entry.id}".toByteArray(),
        )
    }

    private suspend fun bookId(name: String): String =
        when (val saved = data.books.add(name, null)) {
            is BookSave.Saved -> saved.book.id
            is BookSave.NameTaken -> saved.existing.id
            BookSave.NotFound -> error("Örnek kitap eklenemedi: $name")
        }

    /** Seriyi ve tekrar gününü takvimin izin verdiği ölçüde kurar; yanıt bugüne yazılmaz, günlük hedef dolu başlamaz. */
    private suspend fun review(
        entry: SampleEntry,
        id: String,
        today: LocalDate,
    ) {
        if (entry.addedOn >= today) return
        val streak = entry.review.streak
        val count = maxOf(streak, 1)
        val wanted = entry.review.due.minusDays(ReviewSchedule.intervalsInDays[streak])
        val last = wanted.coerceAtMost(today.minusDays(1)).coerceAtLeast(entry.addedOn.plusDays(count - 1L))
        for (back in count - 1 downTo 0) {
            clock.on(last.minusDays(back.toLong())) { data.reviews.answer(id, streak > 0, ReviewSource.CARD) }
        }
    }
}
