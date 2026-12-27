package com.yanlisdefteri.data

import com.yanlisdefteri.data.backup.BackupException
import com.yanlisdefteri.data.backup.BackupFailure
import com.yanlisdefteri.data.backup.BackupLimits
import com.yanlisdefteri.data.backup.ZipBackupService
import com.yanlisdefteri.data.files.InsufficientSpaceException
import com.yanlisdefteri.data.settings.DataStoreSettingsRepository
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.security.MessageDigest
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

private typealias Entries = LinkedHashMap<String, ByteArray>

class BrokenBackupTest : DataTest() {
    private fun unzip(bytes: ByteArray): Entries =
        ZipInputStream(ByteArrayInputStream(bytes)).use { zip ->
            val entries = Entries()
            generateSequence { zip.nextEntry }.forEach { entries[it.name] = zip.readBytes() }
            entries
        }

    private fun zip(entries: Entries): ByteArray {
        val output = ByteArrayOutputStream()
        ZipOutputStream(output).use { zip ->
            entries.forEach { (name, bytes) ->
                zip.putNextEntry(ZipEntry(name))
                zip.write(bytes)
                zip.closeEntry()
            }
        }
        return output.toByteArray()
    }

    private fun sha(bytes: ByteArray) = MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }

    /** Dökümü de güncelleyerek içeriği değiştirir; böylece sonraki denetim katmanı sınanır. */
    private fun Entries.rewrite(
        name: String,
        change: (String) -> String,
    ) {
        val old = getValue(name)
        val new = change(old.decodeToString()).toByteArray()
        this[name] = new
        this["manifest.json"] =
            getValue("manifest.json")
                .decodeToString()
                .replace(""""size":${old.size},"sha256":"${sha(old)}"""", """"size":${new.size},"sha256":"${sha(new)}"""")
                .toByteArray()
    }

    private suspend fun rejected(
        expected: BackupFailure,
        damage: (ByteArray) -> ByteArray,
    ) {
        val source = open()
        source.fill()
        val bytes = damage(source.backup())
        val target = open()
        target.addQuestions(2)
        val before = target.fingerprint()
        val files =
            target.filesRoot
                .walk()
                .filter { it.isFile }
                .map { it.path }
                .toSet()

        val failure =
            try {
                target.restore(bytes)
                null
            } catch (e: BackupException) {
                e.failure
            }

        assertEquals(expected, failure)
        assertEquals(before, target.fingerprint())
        assertEquals(
            files,
            target.filesRoot
                .walk()
                .filter { it.isFile }
                .map { it.path }
                .toSet(),
        )
        assertFalse(target.filesRoot.resolve("staging").exists())
    }

    private fun edited(change: Entries.() -> Unit): (ByteArray) -> ByteArray = { zip(unzip(it).apply(change)) }

    private fun Entries.aFile() = keys.first { it.startsWith("files/") }

    @Test
    fun garbageAndTruncatedInputIsRejected() =
        runBlocking {
            rejected(BackupFailure.CORRUPT) { "bu bir zip değil".toByteArray() }
            rejected(BackupFailure.CORRUPT) { ByteArray(0) }
            rejected(BackupFailure.CORRUPT) { it.copyOf(it.size / 2) }
        }

    @Test
    fun missingAndTamperedEntriesAreRejected() =
        runBlocking {
            rejected(BackupFailure.MISSING_FILE, edited { remove(aFile()) })
            rejected(BackupFailure.CORRUPT, edited { this[aFile()] = byteArrayOf(1) })
            rejected(BackupFailure.CORRUPT, edited { remove("manifest.json") })
        }

    @Test
    fun aNewerVersionIsReportedEvenWithUnknownEntries() =
        runBlocking {
            rejected(
                BackupFailure.NEWER_VERSION,
                edited {
                    rewrite("header.json") { it.replace("\"formatVersion\":1", "\"formatVersion\":2") }
                    this["yeni.bin"] = byteArrayOf(1)
                },
            )
            rejected(
                BackupFailure.NEWER_VERSION,
                edited { rewrite("header.json") { it.replace("\"schemaVersion\":1", "\"schemaVersion\":9") } },
            )
        }

    @Test
    fun pathsOutsideTheStoreAreRejected() =
        runBlocking {
            listOf("files/../../evil", "files/originals/../../../evil", "../evil", "files/databases/notebook.db").forEach {
                rejected(BackupFailure.UNSAFE_ENTRY, edited { this[it] = byteArrayOf(1) })
            }
        }

    @Test
    fun aVeryLongExtensionNeverLeavesAJournalBehind() =
        runBlocking {
            val source = open()
            source.fill()
            val expected = source.fingerprint()
            val entries = unzip(source.backup())
            val old = entries.keys.first { it.startsWith("files/originals/") }
            val long = "files/originals/a." + "a".repeat(120)
            entries[long] = checkNotNull(entries.remove(old))
            entries.rewrite("data.json") { it.replace(old.removePrefix("files/"), long.removePrefix("files/")) }
            entries.rewrite("manifest.json") { it.replace(old, long) }
            val target = open()
            target.addQuestions()

            val failure = runCatching { target.restore(zip(entries)) }.exceptionOrNull()

            assertNull(failure)
            assertFalse(target.filesRoot.resolve("restore-journal.json").exists())
            target.reopen()
            assertEquals(expected, target.fingerprint())
        }

    @Test
    fun aJournalWithAnInvalidNameDoesNotBlockStartup() {
        val journal = notebook.filesRoot.apply { mkdirs() }.resolve("restore-journal.json")
        val path = "originals/a." + "a".repeat(200)
        journal.writeText(
            """{"token":7,"settings":{"model":"","preferences":{}},"added":["$path"],"removed":[]}""",
        )

        notebook.reopen()

        assertFalse(journal.exists())
    }

    @Test
    fun inconsistentRecordsRollBackCompletely() =
        runBlocking {
            rejected(
                BackupFailure.CORRUPT,
                edited { rewrite("data.json") { it.replace(Regex("\"photoId\":\"[^\"]+\""), "\"photoId\":\"yok\"") } },
            )
            rejected(BackupFailure.CORRUPT, edited { rewrite("data.json") { "{}" } })
            rejected(BackupFailure.MISSING_FILE, edited { rewrite("data.json") { it.replace("originals/", "originals/x") } })
        }

    @Test
    fun anExportThatCouldNotBeRestoredIsRefused() =
        runBlocking {
            notebook.fill()
            val settings = DataStoreSettingsRepository(notebook.preferences, ReversingCipher)
            val store = NotebookStore(notebook.database, notebook.files, notebook.clock)
            val needed = unzip(notebook.backup()).size

            listOf(BackupLimits(maxEntryBytes = 10), BackupLimits(maxEntries = needed - 1)).forEach {
                val output = ByteArrayOutputStream()
                val failure = runCatching { ZipBackupService(store, settings, it).export(output) }.exceptionOrNull()
                assertEquals(BackupFailure.TOO_LARGE, (failure as BackupException).failure)
                assertEquals(0, output.size())
            }
            ZipBackupService(store, settings, BackupLimits(maxEntries = needed)).export(ByteArrayOutputStream())
            Unit
        }

    @Test
    fun aHeaderWithUnknownFieldsStillReportsTheVersion() =
        runBlocking {
            rejected(
                BackupFailure.NEWER_VERSION,
                edited {
                    rewrite("header.json") {
                        it.replace("\"formatVersion\":1", "\"formatVersion\":2,\"yeniAlan\":true")
                    }
                },
            )
        }

    @Test
    fun aFileClaimedMissingMustReallyBeAbsentAndSafe() =
        runBlocking {
            fun Entries.claim(path: String) {
                val manifest = getValue("manifest.json").decodeToString()
                this["manifest.json"] = manifest.replace("\"missing\":[]", "\"missing\":[\"$path\"]").toByteArray()
            }
            rejected(BackupFailure.CORRUPT, edited { claim(aFile().removePrefix("files/")) })
            rejected(BackupFailure.UNSAFE_ENTRY, edited { claim("../evil") })
        }

    @Test
    fun aFullDiskIsNotReportedAsACorruptBackup() =
        runBlocking {
            val source = open()
            repeat(40) { source.addQuestions(5) }
            val bytes = source.backup()
            val target = open()
            target.addQuestions()
            val before = target.fingerprint()
            val database = target.database.openHelper.writableDatabase
            // Sınır "disk dolu" hatası verdirir; yazan bağlantıya uygulansın diye işlem içinde konur.
            database.beginTransaction()
            database.setMaximumSize(1)
            database.setTransactionSuccessful()
            database.endTransaction()

            val failure = runCatching { target.restore(bytes) }.exceptionOrNull()

            assertTrue(failure.toString(), failure is InsufficientSpaceException)
            assertEquals(before, target.fingerprint())
            assertFalse(target.filesRoot.resolve("restore-journal.json").exists())
        }

    @Test
    fun aBackupWithoutRequestKeysRestoresThemAsNull() =
        runBlocking {
            val source = open()
            source.data.photoQueue.enqueue(listOf(source.newPhoto()), "istek")
            val old = edited { rewrite("data.json") { it.replace(",\"requestKey\":\"istek\"", "") } }(source.backup())
            val target = open()

            target.restore(old)

            val photo =
                target.database
                    .archive()
                    .photos()
                    .single()
            assertNull(photo.requestKey)
        }

    @Test
    fun sizeAndCountLimitsAreEnforced() =
        runBlocking {
            notebook.fill()
            val bytes = notebook.backup()
            val before = notebook.fingerprint()
            val settings = DataStoreSettingsRepository(notebook.preferences, ReversingCipher)
            val store = NotebookStore(notebook.database, notebook.files, notebook.clock)

            listOf(BackupLimits(maxEntryBytes = 10), BackupLimits(maxEntries = 3)).forEach {
                val failure =
                    runCatching { ZipBackupService(store, settings, it).restore(ByteArrayInputStream(bytes)) }
                        .exceptionOrNull()
                assertEquals(BackupFailure.TOO_LARGE, (failure as BackupException).failure)
            }
            assertEquals(before, notebook.fingerprint())
        }
}
