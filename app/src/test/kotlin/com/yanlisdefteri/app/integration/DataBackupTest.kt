package com.yanlisdefteri.app.integration

import android.app.Application
import android.content.Context
import android.net.Uri
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.yanlisdefteri.app.report.DeletingProvider
import com.yanlisdefteri.app.settings.BackupError
import com.yanlisdefteri.app.settings.BackupResult
import com.yanlisdefteri.app.settings.DataBackupGateway
import com.yanlisdefteri.app.settings.ProcessingGate
import com.yanlisdefteri.app.settings.clearBackupLeftovers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowContentResolver
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException
import java.io.OutputStream
import java.time.LocalDate
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

@RunWith(AndroidJUnit4::class)
@Config(application = Application::class)
class DataBackupTest {
    @get:Rule
    val keyStore = FakeAndroidKeyStore()

    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val clock = MovableClock()
    private val data = testData(context, clock)
    private val provider = DeletingProvider()
    private val target = Uri.parse("content://yedek.test/belge/1")
    private var pauses = 0
    private var paused = false
    private val gate =
        object : ProcessingGate {
            override suspend fun <T> whilePaused(block: suspend () -> T): T {
                pauses++
                paused = true
                return try {
                    block()
                } finally {
                    paused = false
                }
            }
        }
    private val gateway = DataBackupGateway(context, data.backup, data.settings, gate, clock)

    init {
        ShadowContentResolver.registerProviderInternal("yedek.test", provider)
    }

    private fun writeTo(stream: OutputStream) = shadowOf(context.contentResolver).registerOutputStream(target, stream)

    private fun readFrom(bytes: ByteArray) =
        shadowOf(context.contentResolver).registerInputStreamSupplier(target) { ByteArrayInputStream(bytes) }

    private fun failing(message: String) =
        object : OutputStream() {
            override fun write(b: Int) = throw IOException(message)
        }

    private fun backUp(): ByteArray {
        val output = ByteArrayOutputStream()
        writeTo(output)
        assertEquals(BackupResult.Success, runBlocking { gateway.create(target) {} })
        return output.toByteArray()
    }

    private fun entries() = runBlocking { data.questions.observeEntries().first() }

    private fun lastBackup() = runBlocking { gateway.lastBackup.first() }

    private fun temporaryFiles() = File(context.cacheDir, "backup").list().orEmpty().toList()

    @Test
    fun backupDeleteRestoreBringsTheNotebookBack() {
        val id = runBlocking { data.addQuestion("mat.uslu-ifadeler") }
        val image = runBlocking { checkNotNull(data.questions.get(id)) }.imageFile
        val content = data.files.file(image).readBytes()
        val written = mutableListOf<Float?>()
        val output = ByteArrayOutputStream()
        writeTo(output)

        assertEquals(BackupResult.Success, runBlocking { gateway.create(target) { written += it } })

        assertEquals(LocalDate.of(2026, 12, 23), lastBackup())
        assertEquals(1f, checkNotNull(written.last()), 0.001f)
        assertEquals(written.filterNotNull().sorted(), written)
        assertTrue(temporaryFiles().isEmpty())
        runBlocking { data.questions.delete(listOf(id)) }
        assertTrue(entries().isEmpty())

        readFrom(output.toByteArray())
        val restored = mutableListOf<Float?>()
        assertEquals(BackupResult.Success, runBlocking { gateway.restore(target) { restored += it } })

        assertEquals(listOf(id), entries().map { it.id })
        val newImage = runBlocking { checkNotNull(data.questions.get(id)) }.imageFile
        assertArrayEquals(content, data.files.file(newImage).readBytes())
        assertTrue(restored.isNotEmpty() && restored.all { it == null })
        assertEquals(1, pauses)
        assertFalse(paused)
    }

    @Test
    fun failedTargetWriteDeletesTheDocumentAndKeepsTheOldBackupDate() {
        runBlocking { data.addQuestion() }
        writeTo(failing("yazılamadı"))

        assertEquals(BackupResult.Failure(BackupError.UNREADABLE), runBlocking { gateway.create(target) {} })

        assertEquals(listOf(target), provider.deleted)
        assertNull(lastBackup())
        assertTrue(temporaryFiles().isEmpty())

        backUp()
        clock.moveTo("2026-12-25")
        writeTo(failing("write failed: ENOSPC (No space left on device)"))

        assertEquals(BackupResult.Failure(BackupError.NO_SPACE), runBlocking { gateway.create(target) {} })
        assertEquals(LocalDate.of(2026, 12, 23), lastBackup())
    }

    @Test
    fun missingPhotoFileStopsTheBackupAndDeletesOnlyAnEmptyDocument() {
        val id = runBlocking { data.addQuestion() }
        data.files.delete(listOf(runBlocking { checkNotNull(data.questions.get(id)) }.imageFile))
        writeTo(ByteArrayOutputStream())

        assertEquals(BackupResult.Failure(BackupError.MISSING_FILE), runBlocking { gateway.create(target) {} })
        assertEquals(listOf(target), provider.deleted)

        provider.size = 10
        assertEquals(BackupResult.Failure(BackupError.MISSING_FILE), runBlocking { gateway.create(target) {} })
        assertEquals(1, provider.deleted.size)
    }

    @Test
    fun cancellingDuringTheCopyCleansUpAndKeepsNoBackupDate() {
        runBlocking { data.addQuestion() }
        runBlocking {
            val job =
                launch {
                    val own = checkNotNull(coroutineContext[Job])
                    writeTo(
                        object : OutputStream() {
                            override fun write(b: Int) = own.cancel()
                        },
                    )
                    gateway.create(target) {}
                }
            job.join()
            assertTrue(job.isCancelled)
        }

        assertEquals(listOf(target), provider.deleted)
        assertTrue(temporaryFiles().isEmpty())
        assertNull(lastBackup())
    }

    @Test
    fun brokenOrForeignFilesLeaveTheNotebookAsItWas() {
        val id = runBlocking { data.addQuestion() }
        val backup = backUp()
        val foreign =
            ByteArrayOutputStream().also { bytes ->
                ZipOutputStream(bytes).use {
                    it.putNextEntry(ZipEntry("baska.txt"))
                    it.write(1)
                }
            }

        val cases =
            listOf(
                backup.copyOf(backup.size / 2) to BackupError.CORRUPT,
                "yedek değil".toByteArray() to BackupError.NOT_A_BACKUP,
                foreign.toByteArray() to BackupError.NOT_A_BACKUP,
            )
        cases.forEach { (bytes, error) ->
            readFrom(bytes)
            assertEquals(BackupResult.Failure(error), runBlocking { gateway.restore(target) {} })
            assertEquals(listOf(id), entries().map { it.id })
        }
    }

    @Test
    fun leftoverTemporaryFilesAreRemovedAtStartup() {
        val leftover = File(context.cacheDir, "backup/yarim.zip")
        checkNotNull(leftover.parentFile).mkdirs()
        leftover.writeText("yarım")

        clearBackupLeftovers(context)

        assertFalse(leftover.exists())
    }
}
