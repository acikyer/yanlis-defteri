package com.yanlisdefteri.data

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import com.yanlisdefteri.data.db.AppDatabase
import com.yanlisdefteri.data.files.StoreFolder
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.IOException

/** Yazma izni kapatılınca sürecin ayar yazarken ölmesini taklit eder. */
private class BreakableStore(
    private val real: DataStore<Preferences>,
) : DataStore<Preferences> {
    var broken = false

    override val data = real.data

    override suspend fun updateData(transform: suspend (t: Preferences) -> Preferences): Preferences {
        if (broken) throw IOException("kesildi")
        return real.updateData(transform)
    }
}

class RecoveryTest : DataTest() {
    private fun container(
        target: TestNotebook,
        preferences: DataStore<Preferences> = target.preferences,
    ) = DataContainer(target.database, target.files, preferences, ReversingCipher, target.clock, target.boot)

    private fun TestNotebook.journal() = filesRoot.resolve("restore-journal.json")

    private suspend fun sourceBackup(): ByteArray {
        val source = open()
        source.addQuestions(2)
        source.data.settings.setConnection("https://ornek.invalid", "yeni-model")
        return source.backup()
    }

    @Test
    fun aRestoreCutAfterTheRowsIsCompletedAtTheNextStart() =
        runBlocking {
            val bytes = sourceBackup()
            val target = open()
            val old = checkNotNull(target.data.questions.get(target.addQuestions().single()))
            target.data.settings.setConnection("https://ornek.invalid", "eski-model")
            val store = BreakableStore(target.preferences)
            store.broken = true

            val failure = runCatching { container(target, store).backup.restore(ByteArrayInputStream(bytes)) }
            assertTrue(failure.exceptionOrNull() is IOException)
            assertTrue(target.journal().exists())
            assertTrue("eski dosyalar henüz silinmez", target.exists(old.imageFile))

            val restarted = container(target)

            assertFalse(target.journal().exists())
            assertEquals(
                "yeni-model",
                restarted.settings.settings
                    .first()
                    .model,
            )
            assertFalse(target.exists(old.imageFile))
            assertEquals(2, target.count("questions"))
        }

    @Test
    fun aRestoreCutBeforeTheRowsIsRolledBackAtTheNextStart() =
        runBlocking {
            val old = checkNotNull(notebook.data.questions.get(notebook.addQuestions().single()))
            notebook.data.settings.setConnection("https://ornek.invalid", "eski-model")
            val added = notebook.file(StoreFolder.QUESTIONS)
            notebook.journal().writeText(
                """{"token":5,"settings":{"model":"yeni","preferences":{}},""" +
                    """"added":["$added"],"removed":["${old.imageFile}"]}""",
            )

            val restarted = container(notebook)

            assertFalse(notebook.journal().exists())
            assertFalse(notebook.exists(added))
            assertTrue(notebook.exists(old.imageFile))
            assertEquals(
                "eski-model",
                restarted.settings.settings
                    .first()
                    .model,
            )
        }

    private fun startsSafelyWithJournal(content: ByteArray) =
        runBlocking {
            val kept = checkNotNull(notebook.data.questions.get(notebook.addQuestions().single()))
            val unknown = notebook.oldFile()
            notebook.journal().writeBytes(content)

            val restarted = container(notebook)

            assertFalse(notebook.journal().exists())
            assertArrayEquals(content, notebook.filesRoot.resolve("restore-journal.corrupt.json").readBytes())
            assertNotNull(restarted.questions.get(kept.id))
            assertTrue(notebook.exists(kept.imageFile))
            assertEquals("günlük bozukken toplu temizlik yapılmaz", 0, restarted.removeOrphanFiles())
            assertTrue(notebook.exists(unknown))
        }

    @Test
    fun anEmptyJournalDoesNotStopTheStart() {
        startsSafelyWithJournal(ByteArray(0))
    }

    @Test
    fun aHalfWrittenJournalDoesNotStopTheStart() {
        startsSafelyWithJournal("""{"token":5,"settings":{"model":"ye""".toByteArray())
    }

    @Test
    fun aGarbageJournalDoesNotStopTheStart() {
        startsSafelyWithJournal(ByteArray(64) { (it * 37).toByte() })
    }

    @Test
    fun aJournalWithMissingFieldsDoesNotStopTheStart() {
        startsSafelyWithJournal("""{"token":5}""".toByteArray())
    }

    @Test
    fun cleanupRemovesStagingLeftovers() =
        runBlocking {
            val leftover = notebook.files.newStagingDirectory().resolve("a")
            leftover.writeText("x")

            notebook.data.removeOrphanFiles()

            assertFalse(notebook.filesRoot.resolve("staging").exists())
        }

    private fun TestNotebook.oldFile(): String =
        file(StoreFolder.ORIGINALS).also { files.file(it).setLastModified(clock.millis() - 2 * 60 * 60 * 1000) }

    @Test
    fun anEmptyDatabaseNeverTriggersABulkCleanup() =
        runBlocking {
            val photo = notebook.oldFile()

            assertEquals(0, notebook.data.removeOrphanFiles())
            assertTrue(notebook.exists(photo))
            assertNull(notebook.data.corruptDatabaseCopy())
        }

    @Test
    fun aCorruptDatabaseIsSetAsideAndPhotosAreKept() =
        runBlocking {
            val context = notebook.context
            val name = "broken.db"
            val garbage = ByteArray(8192) { (it % 7 + 1).toByte() }
            val path = context.getDatabasePath(name)
            path.parentFile?.mkdirs()
            path.writeBytes(garbage)
            val database = AppDatabase.open(context, name)
            val broken =
                DataContainer(database, notebook.files, notebook.preferences, ReversingCipher, notebook.clock, notebook.boot)
            val photo = notebook.oldFile()

            val copy = broken.corruptDatabaseCopy()

            assertNotNull(copy)
            assertArrayEquals(garbage, checkNotNull(copy).readBytes())
            assertTrue(
                broken.books
                    .observe()
                    .first()
                    .isEmpty(),
            )
            broken.books.add("Kitap", null)
            assertEquals(0, broken.removeOrphanFiles())
            assertTrue(notebook.exists(photo))
            assertTrue(copy.exists())
            database.close()
        }
}
