package com.yanlisdefteri.data

import com.yanlisdefteri.core.model.Difficulty
import com.yanlisdefteri.core.model.MistakeReason
import com.yanlisdefteri.core.model.QuestionKind
import com.yanlisdefteri.core.model.Subject
import com.yanlisdefteri.core.model.TagField
import com.yanlisdefteri.core.sheet.SheetLayout
import com.yanlisdefteri.data.backup.BackupProgress
import com.yanlisdefteri.data.book.BookSave
import com.yanlisdefteri.data.db.QuestionFeaturesEntity
import com.yanlisdefteri.data.db.ReviewSource
import com.yanlisdefteri.data.files.StoreFolder
import com.yanlisdefteri.data.question.AiTags
import com.yanlisdefteri.data.question.Change
import com.yanlisdefteri.data.question.QuestionPatch
import com.yanlisdefteri.data.settings.UserPreferences
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.security.MessageDigest
import java.util.Base64
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

/** Yedekteki tüm kayıtları ve dosya içeriklerini, adlardan bağımsız karşılaştırılabilir metne çevirir. */
suspend fun TestNotebook.fingerprint(): List<String> {
    val archive = database.archive()
    val content = { path: String -> files.file(path).readText() }
    val preferences =
        data.settings.settings
            .first()
            .preferences
    return archive.batches().map { it.toString() } +
        archive.photos().map { it.copy(originalFile = content(it.originalFile)).toString() } +
        archive.books().map { it.toString() } +
        archive.questions().map {
            Json.encodeToString(
                it.copy(
                    imageFile = content(it.imageFile),
                    thumbFile = content(it.thumbFile),
                    solutionFile = it.solutionFile?.let(content),
                ),
            )
        } +
        archive.questionFeatures().map { Json.encodeToString(it) } +
        archive.reviews().map { it.toString() } +
        archive.exams().map { it.toString() } +
        archive.examItems().map { it.toString() } +
        preferences
            .copy(
                sheet = preferences.sheet.copy(logoFile = preferences.sheet.logoFile?.let(content)),
                curriculumFile = preferences.curriculumFile?.let(content),
            ).toString()
}

/** Her tablonun ve her alanın dolu olduğu bir defter. */
suspend fun TestNotebook.fill() {
    val ids = addQuestions(2, AiTags(Subject.MATH, "t1", QuestionKind.TEXT, Difficulty.MEDIUM, 4, setOf(TagField.TOPIC)))
    addQuestions(saved = false)
    val book = (data.books.add("Soru bankası", Subject.MATH) as BookSave.Saved).book
    data.questions.update(
        ids,
        QuestionPatch(bookId = Change(book.id), testName = Change("12"), mistakeReason = Change(MistakeReason.TIME)),
    )
    data.questions.setSolution(ids[0], file(StoreFolder.SOLUTIONS))
    data.questions.setAskTeacher(ids[0], true)
    data.questions.markAsked(ids[0])
    data.questions.markDuplicate(ids[0], ids[1])
    data.questions.keepBoth(ids[0])
    data.reviews.answer(ids[1], true, ReviewSource.QR)
    val exam = checkNotNull(data.exams.start(Subject.MATH, 2, 900)).exam
    data.exams.stop(exam.id)
    data.exams.mark(exam.id, 0, false)
    data.photoQueue.enqueue(listOf(newPhoto()))
    val logo = file(StoreFolder.LOGO)
    val curriculum = file(StoreFolder.CURRICULUM)
    data.settings.setConnection("https://ornek.invalid/v1", "model-a")
    data.settings.setApiKey("gizli-anahtar-123")
    data.settings.updatePreferences {
        UserPreferences(
            sheet = it.sheet.copy(title = "Başlık", logoFile = logo, showQr = false, gapMm = 10.0, layout = SheetLayout.CUTOUT),
            dailyGoal = 7,
            reminderEnabled = false,
            reminderMinutes = 1200,
            lastBookId = book.id,
            lastTestName = "12",
            curriculumFile = curriculum,
        )
    }
}

suspend fun TestNotebook.backup(progress: BackupProgress = BackupProgress { _, _ -> }): ByteArray =
    ByteArrayOutputStream().also { data.backup.export(it, progress) }.toByteArray()

suspend fun TestNotebook.restore(bytes: ByteArray) = data.backup.restore(ByteArrayInputStream(bytes))

class BackupTest : DataTest() {
    private fun entries(bytes: ByteArray): Map<String, String> =
        ZipInputStream(ByteArrayInputStream(bytes)).use { zip ->
            generateSequence { zip.nextEntry }.associate { it.name to zip.readBytes().decodeToString() }
        }

    @Test
    fun everyFieldAndFileSurvivesARoundTripAndReplacesTheNotebook() =
        runBlocking {
            notebook.fill()
            val expected = notebook.fingerprint()
            val steps = mutableListOf<Pair<Long, Long>>()
            val bytes = notebook.backup { done, total -> steps += done to total }
            assertEquals(steps.last().first, steps.last().second)
            assertEquals(
                notebook.clock.millis(),
                notebook.data.settings.settings
                    .first()
                    .lastBackupAt,
            )

            val target = open()
            val old = checkNotNull(target.data.questions.get(target.addQuestions().single()))
            target.data.settings.setConnection("https://baska.invalid", "eski")
            target.data.settings.setApiKey("telefondaki")
            target.restore(bytes)

            assertEquals(expected, target.fingerprint())
            assertFalse(target.exists(old.imageFile))
            val settings =
                target.data.settings.settings
                    .first()
            assertEquals("adres cihazda kalır", "https://baska.invalid", settings.apiUrl)
            assertEquals(
                "telefondaki",
                target.data.settings
                    .aiSettings()
                    ?.apiKey,
            )
            assertEquals("model-a", settings.model)
            assertFalse(target.filesRoot.resolve("staging").exists())
        }

    @Test
    fun aRestoredNotebookFindsTheSameQuestionAndFeaturesAreStoredAsBase64() =
        runBlocking {
            val saved = notebook.addQuestions().single()
            val features = ByteArray(9001) { (it % 251).toByte() }
            notebook.database.questions().putFeatures(listOf(QuestionFeaturesEntity(saved, features)))
            val bytes = notebook.backup()
            val encoded = Base64.getEncoder().encodeToString(features)
            assertEquals(12_004, encoded.length)
            assertTrue(entries(bytes).getValue("data.json").contains("\"features\":\"$encoded\""))

            val target = open()
            target.restore(bytes)
            val fresh = target.addQuestions(saved = false).single()
            val same = { a: ByteArray, b: ByteArray -> if (a.contentEquals(b)) 1.0 else 0.0 }
            val twin = target.data.questions.findSimilar(features, fresh, 0.9, same)

            assertEquals(saved, twin?.question?.id)
        }

    @Test
    fun aRequestKeyStillMatchesAfterARestore() =
        runBlocking {
            val ids = notebook.data.photoQueue.enqueue(listOf(notebook.newPhoto(), notebook.newPhoto()), "istek")
            val target = open()

            target.restore(notebook.backup())

            assertEquals(ids, target.data.photoQueue.enqueue(listOf(target.newPhoto()), "istek"))
            assertEquals(2, target.count("photos"))
        }

    @Test
    fun restoringOntoTheSameNotebookTwiceKeepsItIntact() =
        runBlocking {
            notebook.fill()
            val expected = notebook.fingerprint()
            val bytes = notebook.backup()
            notebook.restore(bytes)
            notebook.restore(bytes)

            assertEquals(expected, notebook.fingerprint())
            val stored = notebook.filesRoot.walk().count { it.isFile }
            assertEquals(entries(bytes).keys.count { it.startsWith("files/") }, stored)
        }

    @Test
    fun theUserDirectionOfFramesIsRestored() =
        runBlocking {
            val id =
                notebook.data.photoQueue
                    .enqueue(listOf(notebook.newPhoto().copy(regionTurns = 1)))
                    .single()

            val target = open()
            target.restore(notebook.backup())

            assertEquals(
                1,
                target.data.photoQueue
                    .get(id)
                    ?.regionTurns,
            )
        }

    @Test
    fun aBackupWrittenWithoutTheDirectionReadsItAsNull() =
        runBlocking {
            val id =
                notebook.data.photoQueue
                    .enqueue(listOf(notebook.newPhoto().copy(regionTurns = 1)))
                    .single()
            val old = withoutRegionTurns(entries(notebook.backup()))

            val target = open()
            target.restore(old)

            val photo = checkNotNull(target.data.photoQueue.get(id))
            assertNull(photo.regionTurns)
        }

    /** Alanın henüz olmadığı sürümün yedeği: alan silinir, bildirim özeti yenilenir. */
    private fun withoutRegionTurns(current: Map<String, String>): ByteArray {
        val before = current.getValue("data.json")
        val after = before.replace("\"regionTurns\":1,", "")
        assertFalse(before == after)
        val manifest =
            current
                .getValue("manifest.json")
                .replace(listing(before), listing(after))
        val rewritten = current + mapOf("data.json" to after, "manifest.json" to manifest)
        val output = ByteArrayOutputStream()
        ZipOutputStream(output).use { zip ->
            rewritten.forEach { (name, text) ->
                zip.putNextEntry(ZipEntry(name))
                zip.write(text.encodeToByteArray())
            }
        }
        return output.toByteArray()
    }

    private fun listing(text: String): String {
        val bytes = text.encodeToByteArray()
        val sha = MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }
        return "\"size\":${bytes.size},\"sha256\":\"$sha\""
    }

    @Test
    fun theBackupNeverContainsTheKeyOrAddress() =
        runBlocking {
            notebook.fill()
            val all = entries(notebook.backup()).values.joinToString()

            assertFalse(
                all.contains("gizli-anahtar") || all.contains(ReversingCipher.encrypt("gizli-anahtar-123")) ||
                    all.contains("ornek.invalid"),
            )
            assertTrue(all.contains("model-a"))
        }

    @Test
    fun anEmptyNotebookRoundTrips() =
        runBlocking {
            val bytes = notebook.backup()
            val target = open()
            target.addQuestions()
            target.restore(bytes)

            assertEquals(0, target.count("questions") + target.count("photos"))
        }

    @Test
    fun cancellingARestoreKeepsTheOldNotebook() =
        runBlocking {
            notebook.fill()
            val bytes = notebook.backup()
            val target = open()
            target.addQuestions()
            val before = target.fingerprint()

            var failure: Throwable? = null
            launch {
                try {
                    target.data.backup.restore(ByteArrayInputStream(bytes)) { _, _ -> cancel() }
                } catch (e: CancellationException) {
                    failure = e
                    throw e
                }
            }.join()

            assertTrue(failure is CancellationException)
            assertEquals(before, target.fingerprint())
            assertFalse(target.filesRoot.resolve("staging").exists())
        }

    @Test
    fun aMissingFileIsSkippedListedAndCounted() =
        runBlocking {
            val id = notebook.addQuestions().single()
            val image = checkNotNull(notebook.data.questions.get(id)).imageFile
            notebook.files.file(image).delete()

            val output = ByteArrayOutputStream()
            val result = notebook.data.backup.export(output)

            assertEquals(1, result.missingFiles)
            val entries = entries(output.toByteArray())
            assertFalse("files/$image" in entries)
            assertTrue(entries.getValue("manifest.json").contains("\"missing\":[\"$image\"]"))
        }

    @Test
    fun aBackupWithAMissingFileRestores() =
        runBlocking {
            val (first, second) = notebook.addQuestions(2)
            notebook.files.file(checkNotNull(notebook.data.questions.get(first)).imageFile).delete()
            val bytes = notebook.backup()

            val target = open()
            target.restore(bytes)

            val lost = checkNotNull(target.data.questions.get(first))
            assertFalse(target.exists(lost.imageFile))
            assertTrue(target.exists(lost.thumbFile))
            assertTrue(target.exists(checkNotNull(target.data.questions.get(second)).imageFile))
        }
}
