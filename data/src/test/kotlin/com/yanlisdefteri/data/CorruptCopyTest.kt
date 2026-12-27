package com.yanlisdefteri.data

import android.database.sqlite.SQLiteException
import com.yanlisdefteri.data.backup.BackupException
import com.yanlisdefteri.data.db.AppDatabase
import com.yanlisdefteri.data.db.CorruptCopy
import com.yanlisdefteri.data.db.PhotoSource
import com.yanlisdefteri.data.files.StoreFolder
import com.yanlisdefteri.data.queue.NewPhoto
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
import java.io.File
import java.io.IOException
import java.io.RandomAccessFile

class CorruptCopyTest : DataTest() {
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
