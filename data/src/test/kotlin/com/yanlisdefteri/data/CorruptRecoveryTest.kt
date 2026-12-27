package com.yanlisdefteri.data

import com.yanlisdefteri.data.db.AppDatabase
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.File
import java.io.IOException

class CorruptRecoveryTest : DataTest() {
    private class CutRestore(
        val target: TestNotebook,
        val backup: ByteArray,
        val oldImage: String,
        val added: List<String>,
    )

    private fun TestNotebook.journal() = filesRoot.resolve("restore-journal.json")

    private fun TestNotebook.databaseFile(): File = context.getDatabasePath(databaseName)

    private fun TestNotebook.container(database: AppDatabase) =
        DataContainer(database, files, preferences, ReversingCipher, clock, boot)

    /** Satırlar yazılmış, ayarlar yazılamadığı için günlüğü bekleyen bir geri yükleme. */
    private suspend fun cutAfterTheRows(): CutRestore {
        val source = open()
        source.addQuestions(2)
        source.data.settings.setConnection("https://ornek.invalid", "yeni-model")
        val bytes = source.backup()
        val target = open()
        val old = checkNotNull(target.data.questions.get(target.addQuestions().single()))
        val store = BreakableStore(target.preferences)
        store.broken = true
        val cut =
            runCatching {
                DataContainer(target.database, target.files, store, ReversingCipher, target.clock, target.boot)
                    .backup
                    .restore(ByteArrayInputStream(bytes))
            }
        assertTrue(cut.exceptionOrNull() is IOException)
        assertTrue(target.journal().exists())
        val added = target.database.archive().referencedFiles()
        assertFalse(added.isEmpty())
        return CutRestore(target, bytes, old.imageFile, added)
    }

    @Test
    fun aPendingRestoreKeepsAddedFilesWhenTheDatabaseTurnsOutCorrupt() =
        runBlocking {
            val cut = cutAfterTheRows()
            val target = cut.target
            val journal = target.journal().readBytes()
            target.database.close()
            val path = target.databaseFile()
            listOf("-wal", "-shm", "-journal").forEach { File(path.path + it).delete() }
            path.writeBytes(ByteArray(8192) { (it % 7 + 1).toByte() })

            val database = AppDatabase.open(target.context, target.databaseName)
            val restarted = target.container(database)

            assertNotNull(restarted.corruptDatabaseCopy())
            cut.added.forEach { assertTrue(it, target.exists(it)) }
            assertFalse(target.journal().exists())
            assertArrayEquals(journal, target.filesRoot.resolve("restore-journal.corrupt.json").readBytes())

            restarted.backup.restore(ByteArrayInputStream(cut.backup))

            assertFalse(target.journal().exists())
            val rows = database.archive().referencedFiles()
            assertEquals(cut.added.size, rows.size)
            (rows + cut.added).forEach { assertTrue(it, target.exists(it)) }
            assertEquals(
                "yeni-model",
                restarted.settings.settings
                    .first()
                    .model,
            )
            database.close()
        }

    @Test
    fun anOlderCorruptCopyDoesNotStopACommittedRestoreFromCompleting() =
        runBlocking {
            val cut = cutAfterTheRows()
            val target = cut.target
            val path = target.databaseFile()
            path.resolveSibling("${path.name}.corrupt-1").writeText("eski")

            val restarted = target.container(target.database)

            assertFalse(target.journal().exists())
            assertFalse(target.exists(cut.oldImage))
            cut.added.forEach { assertTrue(it, target.exists(it)) }
            assertEquals(
                "yeni-model",
                restarted.settings.settings
                    .first()
                    .model,
            )
        }
}
