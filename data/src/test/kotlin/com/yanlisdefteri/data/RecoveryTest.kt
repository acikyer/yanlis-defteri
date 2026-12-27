package com.yanlisdefteri.data

import android.database.sqlite.SQLiteException
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import com.yanlisdefteri.data.backup.BackupException
import com.yanlisdefteri.data.db.AppDatabase
import com.yanlisdefteri.data.db.CorruptCopy
import com.yanlisdefteri.data.db.PhotoSource
import com.yanlisdefteri.data.files.StoreFolder
import com.yanlisdefteri.data.queue.NewPhoto
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException
import java.io.RandomAccessFile
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

/** Yazma izni kapatılınca sürecin ayar yazarken ölmesini taklit eder. */
internal class BreakableStore(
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

    @Test
    fun aPendingRestoreWaitsWhileTheDatabaseCannotBeOpened() =
        runBlocking {
            val bytes = sourceBackup()
            val target = open()
            val old = checkNotNull(target.data.questions.get(target.addQuestions().single()))
            val store = BreakableStore(target.preferences)
            store.broken = true
            val cut = runCatching { container(target, store).backup.restore(ByteArrayInputStream(bytes)) }
            assertTrue(cut.exceptionOrNull() is IOException)
            val journal = target.journal().readText()
            val files = target.storedFiles()
            target.database.close()
            val path = target.context.getDatabasePath(target.databaseName)
            val parked = path.resolveSibling("${path.name}.parked")
            assertTrue(path.renameTo(parked))
            // Yerinde dolu bir klasör durdukça SQLite veritabanını açamaz.
            path.resolve("engel").mkdirs()

            val unopened = AppDatabase.open(target.context, target.databaseName)
            val blocked =
                DataContainer(unopened, target.files, target.preferences, ReversingCipher, target.clock, target.boot)

            val cleanup = runCatching { blocked.removeOrphanFiles() }
            assertTrue(cleanup.exceptionOrNull() is SQLiteException)
            val again = runCatching { blocked.backup.restore(ByteArrayInputStream(bytes)) }
            assertTrue(again.exceptionOrNull() is SQLiteException)
            assertEquals(journal, target.journal().readText())
            assertEquals(files, target.storedFiles())
            unopened.close()

            assertTrue(path.deleteRecursively())
            assertTrue(parked.renameTo(path))
            val reopened = AppDatabase.open(target.context, target.databaseName)
            val restarted =
                DataContainer(reopened, target.files, target.preferences, ReversingCipher, target.clock, target.boot)

            assertFalse(target.journal().exists())
            assertEquals(
                "yeni-model",
                restarted.settings.settings
                    .first()
                    .model,
            )
            val rows = reopened.archive().referencedFiles()
            assertEquals(2, rows.count { it.startsWith("questions/") })
            rows.forEach { assertTrue(it, target.exists(it)) }
            assertFalse(target.exists(old.imageFile))
            reopened.close()
        }

    private fun TestNotebook.storedFiles(): Set<String> =
        StoreFolder.entries
            .flatMap {
                filesRoot
                    .resolve(it.directory)
                    .listFiles()
                    .orEmpty()
                    .toList()
            }.map { it.relativeTo(filesRoot).invariantSeparatorsPath }
            .toSet()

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
            notebook.age(kept.imageFile)
            assertEquals("kenara alınan günlük temizliği durdurmaz", 1, restarted.removeOrphanFiles())
            assertFalse(notebook.exists(unknown))
            assertTrue(notebook.exists(kept.imageFile))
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

    @Test
    fun cleanupDoesNotWaitForARunningBackup() =
        runBlocking<Unit> {
            notebook.addQuestions()
            val orphan = notebook.oldFile()
            val writing = CountDownLatch(1)
            val release = CountDownLatch(1)
            val export =
                launch(Dispatchers.IO) {
                    notebook.data.backup.export(ByteArrayOutputStream()) { _, _ ->
                        writing.countDown()
                        release.await()
                    }
                }
            try {
                assertTrue(writing.await(10, TimeUnit.SECONDS))

                assertEquals(0, withTimeout(10_000) { notebook.data.removeOrphanFiles() })
                assertTrue(notebook.exists(orphan))
            } finally {
                release.countDown()
            }
            export.join()

            assertEquals(1, notebook.data.removeOrphanFiles())
            assertFalse(notebook.exists(orphan))
        }

    private fun TestNotebook.age(path: String) {
        assertTrue(files.file(path).setLastModified(clock.millis() - 2 * 60 * 60 * 1000))
    }

    private fun TestNotebook.oldFile(): String = file(StoreFolder.ORIGINALS).also { age(it) }

    private suspend fun TestNotebook.setLogo(): String =
        file(StoreFolder.LOGO).also { logo ->
            data.settings.updatePreferences { it.copy(sheet = it.sheet.copy(logoFile = logo)) }
        }

    @Test
    fun aBrokenJournalAfterTheRowsKeepsEveryFileTheRowsAndSettingsShow() =
        runBlocking {
            val source = open()
            source.addQuestions(2)
            source.setLogo()
            source.data.settings.setConnection("https://ornek.invalid", "yeni-model")
            val bytes = source.backup()
            val target = open()
            val old = checkNotNull(target.data.questions.get(target.addQuestions().single()))
            val oldLogo = target.setLogo()
            target.data.settings.setConnection("https://ornek.invalid", "eski-model")
            val store = BreakableStore(target.preferences)
            store.broken = true
            val failure = runCatching { container(target, store).backup.restore(ByteArrayInputStream(bytes)) }
            assertTrue(failure.exceptionOrNull() is IOException)
            target.journal().writeText("bozuk")

            val restarted = container(target)

            assertEquals(2, target.count("questions"))
            assertEquals(
                "eski-model",
                restarted.settings.settings
                    .first()
                    .model,
            )
            val shown = target.database.archive().referencedFiles() + oldLogo
            target.filesRoot
                .walk()
                .filter { it.isFile && it.parentFile?.parentFile == target.filesRoot }
                .forEach { target.age(it.relativeTo(target.filesRoot).invariantSeparatorsPath) }
            assertTrue(restarted.removeOrphanFiles() > 0)
            shown.forEach { assertTrue(it, target.exists(it)) }
            assertFalse(target.exists(old.imageFile))
        }

    @Test
    fun backupAndRestoreWorkAfterABrokenJournalIsSetAside() =
        runBlocking {
            notebook.addQuestions(2)
            val logo = notebook.setLogo()
            notebook.journal().writeText("bozuk")
            val restarted = container(notebook)
            val output = ByteArrayOutputStream()

            assertEquals(0, restarted.backup.export(output).missingFiles)
            val target = open()
            target.journal().apply { parentFile?.mkdirs() }.writeText("bozuk")
            val other = container(target)
            other.backup.restore(ByteArrayInputStream(output.toByteArray()))
            restarted.backup.restore(ByteArrayInputStream(output.toByteArray()))

            assertEquals(2, target.count("questions"))
            assertEquals(2, notebook.count("questions"))
            assertFalse(target.journal().exists())
            assertFalse(notebook.journal().exists())
            assertFalse("eski logo geri yüklemede silinir", notebook.exists(logo))
            val restored =
                restarted.settings.settings
                    .first()
                    .preferences.sheet.logoFile
            assertTrue(notebook.exists(checkNotNull(restored)))
        }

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
            val sidecars = listOf("-wal", "-shm", "-journal").map { File(copy.path + it).apply { writeText("x") } }

            val queued = notebook.oldFile()
            broken.photoQueue.enqueue(listOf(NewPhoto(queued, PhotoSource.CAMERA)))
            broken.dismissCorruptDatabase(copy.name)

            assertNull(broken.corruptDatabaseCopy())
            assertFalse(copy.exists())
            assertTrue(sidecars.none { it.exists() })
            assertFalse(notebook.exists(photo))
            assertTrue(notebook.exists(queued))
            database.close()
        }

    @Test
    fun confirmingOnAnEmptyNotebookDeletesOldPhotosButNotNewOnes() =
        runBlocking {
            File("${notebook.database.openHelper.writableDatabase.path}.corrupt-1").writeText("x")
            val old = notebook.oldFile()
            val fresh = notebook.file(StoreFolder.ORIGINALS)
            notebook.files.file(fresh).setLastModified(notebook.clock.millis())

            assertEquals(0, notebook.data.removeOrphanFiles())
            assertTrue(notebook.exists(old))

            notebook.data.dismissCorruptDatabase(seen())

            assertFalse(notebook.exists(old))
            assertTrue(notebook.exists(fresh))
        }

    private suspend fun seen(): String = checkNotNull(notebook.data.corruptCopyState.first()).name

    private fun databasePath(): String = checkNotNull(notebook.database.openHelper.writableDatabase.path)

    @Test
    fun aCopyNewerThanTheConfirmedOneIsKeptTogetherWithThePhotos() =
        runBlocking {
            val path = databasePath()
            val older = listOf("$path.corrupt-1", "$path.corrupt-2", "$path.corrupt-2-wal").map { File(it) }
            older.forEach { it.writeText("x") }
            val confirmed = seen()
            val newer = listOf("$path.corrupt-3", "$path.corrupt-3-wal").map { File(it).apply { writeText("x") } }
            val photo = notebook.oldFile()

            notebook.data.dismissCorruptDatabase(confirmed)

            assertTrue(older.none { it.exists() })
            assertTrue(newer.all { it.exists() })
            assertTrue(notebook.exists(photo))
            assertEquals(newer.first().name, seen())
        }

    @Test
    fun aCleanupQueryFailureDoesNotEscapeAndKeepsThePhotos() =
        runBlocking {
            File("${databasePath()}.corrupt-1").writeText("x")
            val photo = notebook.oldFile()
            val confirmed = seen()
            notebook.database.openHelper.writableDatabase
                .execSQL("ALTER TABLE questions RENAME TO missing")

            notebook.data.dismissCorruptDatabase(confirmed)

            assertNull(notebook.data.corruptCopyState.first())
            assertTrue(notebook.exists(photo))
        }

    @Test
    fun aNewDatabaseCorruptedDuringCleanupIsSetAsideAndKept() =
        runBlocking {
            val path = databasePath()
            File("$path.corrupt-1").writeText("x")
            val photo = notebook.oldFile()
            val confirmed = seen()
            breakTable("questions")

            notebook.data.dismissCorruptDatabase(confirmed)

            assertFalse(File("$path.corrupt-1").exists())
            assertNotNull(notebook.data.corruptDatabaseCopy())
            assertTrue(notebook.exists(photo))
        }

    // Başlık sağlam kalır; bozulma ancak tablo okununca görülür.
    private fun breakTable(table: String) {
        val db = notebook.database.openHelper.writableDatabase

        fun number(sql: String): Long =
            db.query(sql).use {
                check(it.moveToFirst())
                it.getLong(0)
            }
        val root = number("SELECT rootpage FROM sqlite_master WHERE name = '$table'")
        val size = number("PRAGMA page_size")
        db.query("PRAGMA wal_checkpoint(TRUNCATE)").use { it.moveToFirst() }
        val path = checkNotNull(db.path)
        notebook.database.openHelper.close()
        RandomAccessFile(path, "rw").use {
            it.seek((root - 1) * size)
            it.write(ByteArray(size.toInt()) { 0x55 })
        }
    }

    @Test
    fun anOpenSubscriptionSeesACorruptionFromEveryState() =
        runBlocking {
            val path = checkNotNull(notebook.database.openHelper.writableDatabase.path)
            val states = Channel<CorruptCopy?>(Channel.UNLIMITED)
            val subscription = launch { notebook.data.corruptCopyState.collect(states::send) }

            suspend fun next() = withTimeout(10_000) { states.receive() }

            fun corrupt() {
                notebook.database.openHelper.close()
                listOf("-wal", "-shm", "-journal").forEach { File(path + it).delete() }
                File(path).writeBytes(ByteArray(8192) { (it % 7 + 1).toByte() })
                notebook.database.openHelper.writableDatabase
            }
            assertNull(next())

            corrupt()
            assertEquals(false, next()?.restored)
            corrupt()
            assertEquals(false, next()?.restored)
            notebook.restore(notebook.backup())
            assertEquals(true, next()?.restored)
            corrupt()
            assertEquals(false, next()?.restored)
            subscription.cancel()
        }

    @Test
    fun aCopyMadeAfterTheClockWentBackIsStillTheNewest() =
        runBlocking {
            val path = databasePath()
            val ahead = System.currentTimeMillis() + 24L * 60 * 60 * 1000
            val older = listOf("$path.corrupt-$ahead", "$path.corrupt-$ahead-restored").map { File(it) }
            older.forEach { it.writeText("x") }
            notebook.database.openHelper.close()
            listOf("-wal", "-shm", "-journal").forEach { File(path + it).delete() }
            File(path).writeBytes(ByteArray(8192) { (it % 7 + 1).toByte() })

            val state = notebook.data.corruptCopyState.first()

            assertEquals(CorruptCopy("${File(path).name}.corrupt-${ahead + 1}", false), state)
            notebook.data.dismissCorruptDatabase(checkNotNull(state).name)
            assertTrue(older.none { it.exists() })
            assertNull(notebook.data.corruptCopyState.first())
        }

    @Test
    fun aDatabaseThatCannotBeOpenedFailsTheDismissalWithoutDeletingAnything() =
        runBlocking {
            val name = "unopenable.db"
            val path = notebook.context.getDatabasePath(name)
            assertTrue(path.mkdirs())
            val copy = File("${path.path}.corrupt-1").apply { writeText("x") }
            val photo = notebook.oldFile()
            val database = AppDatabase.open(notebook.context, name)
            val broken =
                DataContainer(database, notebook.files, notebook.preferences, ReversingCipher, notebook.clock, notebook.boot)

            val failure = runCatching { broken.dismissCorruptDatabase(copy.name) }.exceptionOrNull()

            assertTrue("$failure", failure is IOException)
            assertTrue(generateSequence(failure) { it.cause }.any { it is SQLiteException })
            assertTrue(copy.exists())
            assertTrue(notebook.exists(photo))
            database.close()
        }

    @Test
    fun aRestoreAfterCorruptionIsRememberedAndKeepsTheCopy() =
        runBlocking {
            val backup = notebook.backup()
            val copy = File("${notebook.database.openHelper.writableDatabase.path}.corrupt-1").apply { writeText("x") }
            assertEquals(
                false,
                notebook.data.corruptCopyState
                    .first()
                    ?.restored,
            )
            assertThrows(BackupException::class.java) { runBlocking { notebook.restore(ByteArray(0)) } }
            assertEquals(
                false,
                notebook.data.corruptCopyState
                    .first()
                    ?.restored,
            )

            notebook.restore(backup)

            val reopened = notebook.reopen()
            assertEquals(true, reopened.corruptCopyState.first()?.restored)
            assertEquals(0, reopened.removeOrphanFiles())
            assertTrue(copy.exists())

            reopened.dismissCorruptDatabase(copy.name)

            assertNull(reopened.corruptCopyState.first())
            assertFalse(File("${copy.path}-restored").exists())
        }

    @Test
    fun aNewCorruptionAfterARestoreIsNotReportedAsRestored() =
        runBlocking {
            val path = notebook.database.openHelper.writableDatabase.path
            File("$path.corrupt-1").writeText("x")
            notebook.restore(notebook.backup())

            File("$path.corrupt-2").writeText("x")

            assertEquals(
                false,
                notebook.data.corruptCopyState
                    .first()
                    ?.restored,
            )
        }
}
