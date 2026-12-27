package com.yanlisdefteri.app.integration

import android.net.Uri
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.yanlisdefteri.app.processing.work.ProcessingScheduler.Companion.LABEL_WORK
import com.yanlisdefteri.app.processing.work.SchedulerProcessingGate
import com.yanlisdefteri.app.processing.work.WorkTestEnvironment
import com.yanlisdefteri.app.settings.BackupError
import com.yanlisdefteri.app.settings.BackupResult
import com.yanlisdefteri.app.settings.ConnectionSettings
import com.yanlisdefteri.app.settings.DataBackupGateway
import com.yanlisdefteri.data.backup.BackupProgress
import com.yanlisdefteri.data.backup.BackupService
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeoutOrNull
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.InputStream

private const val BLOCKED_MILLIS = 500L

@RunWith(AndroidJUnit4::class)
class ProcessingWiringTest {
    private val environment = WorkTestEnvironment()
    private val application = environment.application
    private val data = environment.harness.data
    private val locks = environment.locks
    private val target = Uri.parse("content://yedek.test/belge/1")

    private fun archive(): ByteArray {
        val output = ByteArrayOutputStream()
        runBlocking { data.backup.export(output) }
        return output.toByteArray()
    }

    private fun readFrom(bytes: ByteArray) =
        shadowOf(application.contentResolver).registerInputStreamSupplier(target) { ByteArrayInputStream(bytes) }

    private fun gateway(backup: BackupService) =
        DataBackupGateway(
            application,
            backup,
            data.settings,
            SchedulerProcessingGate(environment.scheduler, locks),
        )

    private fun labelWorks() = environment.works(LABEL_WORK)

    @Test
    fun restoreRunsWithBothLocksHeldAndNothingGetsScheduled() {
        var locked = false
        var scheduled = -1
        val observed =
            object : BackupService by data.backup {
                override suspend fun restore(
                    input: InputStream,
                    progress: BackupProgress,
                ) {
                    locked = locks.processing.isLocked && locks.label.isLocked
                    environment.scheduler.startLabeling()
                    scheduled = labelWorks().size
                    data.backup.restore(input, progress)
                }
            }
        readFrom(archive())

        assertEquals(BackupResult.Success(), runBlocking { gateway(observed).restore(target) {} })

        assertTrue(locked)
        assertEquals(0, scheduled)
        assertFalse(locks.processing.isLocked || locks.label.isLocked)
    }

    @Test
    fun failedRestoreReleasesTheGate() {
        val bytes = archive()
        readFrom(bytes.copyOf(bytes.size / 2))

        val result = runBlocking { gateway(data.backup).restore(target) {} }

        assertEquals(BackupResult.Failure(BackupError.CORRUPT), result)
        assertFalse(locks.processing.isLocked || locks.label.isLocked)
        runBlocking { environment.scheduler.startLabeling() }
        assertEquals(1, labelWorks().size)
    }

    @Test
    fun appRestoreWaitsForTheProcessingGate() {
        val container = application.container
        readFrom(archive())

        runBlocking {
            val held = CompletableDeferred<Unit>()
            val release = CompletableDeferred<Unit>()
            val holder =
                launch(Dispatchers.Default) {
                    container.processing.gate.whilePaused {
                        held.complete(Unit)
                        release.await()
                    }
                }
            held.await()
            val restore = async(Dispatchers.Default) { container.settingsDependencies.backupGateway.restore(target) {} }

            assertNull(withTimeoutOrNull(BLOCKED_MILLIS) { restore.await() })
            release.complete(Unit)

            assertEquals(BackupResult.Success(), restore.await())
            holder.join()
        }
    }

    @Test
    fun savingAChangedConnectionInTheAppSchedulesLabelingOnce() {
        val store = application.container.settingsDependencies.connectionStore
        val settings = ConnectionSettings("https://ornek.test/v1", model = "ornek-model")

        runBlocking { store.save(settings) }
        val first = labelWorks().map { it.id }
        runBlocking { store.save(settings) }

        assertEquals(1, first.size)
        assertEquals(first, labelWorks().map { it.id })
    }
}
