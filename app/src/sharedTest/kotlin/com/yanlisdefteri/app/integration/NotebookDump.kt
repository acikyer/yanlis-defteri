package com.yanlisdefteri.app.integration

import com.yanlisdefteri.app.AppContainer
import com.yanlisdefteri.core.model.MistakeReason
import com.yanlisdefteri.core.model.Subject
import com.yanlisdefteri.data.book.BookSave
import com.yanlisdefteri.data.db.ReviewSource
import com.yanlisdefteri.data.question.Change
import com.yanlisdefteri.data.question.QuestionPatch
import kotlinx.coroutines.runBlocking
import java.io.ByteArrayOutputStream
import java.security.MessageDigest
import java.util.zip.ZipInputStream

/** Etiketli, tekrar edilmiş ve öğretmene sorulacak sorular; kimlikleri döner. */
fun RealApp.seedNotebook(): List<String> =
    runBlocking {
        val data = container.data
        clock.moveTo("2026-12-15")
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
        clock.moveTo("2026-12-22")
        data.reviews.answer(first, solved = true, source = ReviewSource.CARD)
        data.reviews.answer(second, solved = false, source = ReviewSource.CARD)
        clock.moveTo("2026-12-23")
        listOf(first, second, third)
    }

/** Yedek zip'inin girişleri. */
fun unzip(bytes: ByteArray): Map<String, ByteArray> =
    ZipInputStream(bytes.inputStream()).use { zip ->
        generateSequence { zip.nextEntry }.associate { it.name to zip.readBytes() }
    }

/**
 * Defterin bütün tabloları, ayarları ve dosyaları. [ignoreNames] geri yüklemede değişen dosya adlarını
 * içerik özetiyle değiştirir.
 */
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
    MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(java.util.Locale.ROOT, it) }
