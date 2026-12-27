package com.yanlisdefteri.app.e2e

import com.yanlisdefteri.app.AppContainer
import com.yanlisdefteri.app.testing.seed.SeededApp
import com.yanlisdefteri.app.testing.seed.ShiftedClock
import com.yanlisdefteri.app.testing.syntheticImage
import com.yanlisdefteri.core.edit.EditRecipe
import com.yanlisdefteri.core.model.MistakeReason
import com.yanlisdefteri.core.model.Subject
import com.yanlisdefteri.data.book.BookSave
import com.yanlisdefteri.data.db.PhotoSource
import com.yanlisdefteri.data.db.ReviewSource
import com.yanlisdefteri.data.files.StoreFolder
import com.yanlisdefteri.data.question.AiTags
import com.yanlisdefteri.data.question.Change
import com.yanlisdefteri.data.question.NewQuestion
import com.yanlisdefteri.data.question.QuestionImage
import com.yanlisdefteri.data.question.QuestionPatch
import com.yanlisdefteri.data.queue.NewPhoto
import kotlinx.coroutines.runBlocking
import java.io.ByteArrayOutputStream
import java.security.MessageDigest
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import java.util.zip.ZipInputStream

private val turkish = Locale.forLanguageTag("tr-TR")

/** Test günü hangisi olursa olsun bu haftanın ve geçen haftanın sınırları; üretim hesabı çağrılmaz. */
class Weeks(
    today: LocalDate,
) {
    val thisMonday: LocalDate = today.minusDays(today.dayOfWeek.value - 1L)
    val lastMonday: LocalDate = thisMonday.minusDays(7)
    val lastSunday: LocalDate = thisMonday.minusDays(1)
}

/** "23 Aralık" */
fun dayText(day: LocalDate): String = day.format(DateTimeFormatter.ofPattern("d MMMM", turkish))

/** Başka yıldaki günde yıl da yazılır. */
fun dayText(
    day: LocalDate,
    today: LocalDate,
): String = if (day.year == today.year) dayText(day) else "${dayText(day)} ${day.year}"

/** "21–27 Aralık"; ay ya da yıl değişiyorsa iki uçta da yazılır. */
fun rangeText(
    monday: LocalDate,
    withYear: Boolean = false,
): String {
    val sunday = monday.plusDays(6)
    val end = dayText(sunday)
    return when {
        monday.year != sunday.year -> "${dayText(monday)} ${monday.year}–$end ${sunday.year}"
        else -> {
            val start = if (monday.month == sunday.month) "${monday.dayOfMonth}" else dayText(monday)
            if (withYear) "$start–$end ${sunday.year}" else "$start–$end"
        }
    }
}

/** [block] süresince saat [day] gününü gösterir; bugün için saat kaydırılmaz, kayıt ileri tarihli olmaz. */
suspend fun <T> SeededApp.on(
    day: LocalDate,
    block: suspend () -> T,
): T = if (day == today) block() else (container.clock as ShiftedClock).on(day, block)

/** Geçen hafta eklenip [reviewedOn] günü tekrar edilmiş, etiketli üç soru; kimlikleri döner. */
fun SeededApp.seedNotebook(reviewedOn: LocalDate = today): List<String> =
    runBlocking {
        val ids =
            on(Weeks(today).lastMonday.plusDays(1)) {
                val first = container.addQuestion("birinci", "mat.uslu-ifadeler")
                val second = container.addQuestion("ikinci", "mat.ucgenler")
                val third = container.addQuestion("üçüncü", subject = Subject.SCIENCE)
                val book = (data.books.add("Deneme Kitabı", Subject.MATH) as BookSave.Saved).book
                val patch =
                    QuestionPatch(
                        bookId = Change(book.id),
                        testName = Change("Test 3"),
                        questionNo = Change(7),
                        mistakeReason = Change(MistakeReason.CARELESSNESS),
                    )
                check(data.questions.update(listOf(first), patch))
                data.questions.setAskTeacher(second, true)
                listOf(first, second, third)
            }
        on(reviewedOn) {
            data.reviews.answer(ids[0], solved = true, source = ReviewSource.CARD)
            data.reviews.answer(ids[1], solved = false, source = ReviewSource.CARD)
        }
        ids
    }

/** Gerçek kuyruktan geçirip [label] yazılı görseliyle deftere kaydeder. */
suspend fun AppContainer.addQuestion(
    label: String,
    topicId: String? = null,
    subject: Subject = Subject.MATH,
): String {
    fun image(folder: StoreFolder) =
        data.files.write(folder, "png") { output ->
            syntheticImage("$label ${folder.name}", 900, 600).inputStream().use { it.copyTo(output) }
        }
    data.photoQueue.enqueue(listOf(NewPhoto(image(StoreFolder.ORIGINALS), PhotoSource.CAMERA)))
    val photo = checkNotNull(data.photoQueue.claimNext())
    val question =
        QuestionImage(
            recipe = EditRecipe(),
            imageFile = image(StoreFolder.QUESTIONS),
            thumbFile = image(StoreFolder.THUMBS),
            widthPx = 900,
            heightPx = 600,
            textHeightPx = 30.0,
            sourceDpi = 300,
            hasColor = false,
            lowQuality = false,
            contentHash = label.toByteArray(),
        )
    val tags = AiTags(subject = subject, topicId = topicId)
    return data.photoQueue.complete(photo.id, listOf(NewQuestion(question, tags, saved = true))).single()
}

/** Yedek zip'inin girişleri. */
fun unzip(bytes: ByteArray): Map<String, ByteArray> =
    ZipInputStream(bytes.inputStream()).use { zip ->
        generateSequence { zip.nextEntry }.associate { it.name to zip.readBytes() }
    }

/** Bütün tablolar, ayarlar, dosyalar. [ignoreNames]: geri yüklemede değişen adlar yerine içerik özeti. */
fun AppContainer.dump(ignoreNames: Boolean = false): String {
    val output = ByteArrayOutputStream()
    runBlocking { data.backup.export(output) }
    val entries = unzip(output.toByteArray())
    val files = entries.filterKeys { it.startsWith("files/") }.mapKeys { it.key.removePrefix("files/") }
    val hashes = files.mapValues { sha(it.value) }
    var text = String(entries.getValue("data.json")) + "\n" + String(entries.getValue("settings.json"))
    if (ignoreNames) hashes.forEach { (name, hash) -> text = text.replace(name, hash) }
    val list = hashes.map { (name, hash) -> if (ignoreNames) hash else "$name=$hash" }.sorted()
    return "$text\n$list"
}

private fun sha(bytes: ByteArray): String =
    MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(Locale.ROOT, it) }
