package com.yanlisdefteri.app.ui.settings

import android.net.Uri
import androidx.lifecycle.ViewModelStore
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.yanlisdefteri.app.settings.BackupError
import com.yanlisdefteri.app.settings.BackupResult
import com.yanlisdefteri.data.settings.ThemeMode
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(AndroidJUnit4::class)
class BackupViewModelTest {
    private val dispatcher = UnconfinedTestDispatcher()
    private val gateway = FakeBackupGateway()
    private val first = Uri.parse("content://ornek.test/1")
    private val second = Uri.parse("content://ornek.test/2")

    private fun backupModel(): BackupViewModel =
        BackupViewModel(BackupController(gateway, CoroutineScope(dispatcher)), gateway.lastBackup)

    @Before
    fun setUp() = Dispatchers.setMain(dispatcher)

    @After
    fun tearDown() = Dispatchers.resetMain()

    @Test
    fun createReportsProgressThenSuccess() {
        val model = backupModel()
        val gate = CompletableDeferred<Unit>().also { gateway.gate = it }

        model.create(first)
        gateway.progress?.invoke(0.5f)
        assertEquals(BackupUiState.Running(BackupOperation.CREATE, 0.5f), model.state.value)
        gate.complete(Unit)

        assertEquals(BackupUiState.Succeeded(BackupOperation.CREATE), model.state.value)
        model.dismiss()
        assertEquals(BackupUiState.Idle, model.state.value)
    }

    @Test
    fun everyErrorReachesTheStateForBothOperations() {
        val model = backupModel()
        BackupError.entries.forEach { error ->
            gateway.result = BackupResult.Failure(error)
            model.create(first)
            assertEquals(BackupUiState.Failed(BackupOperation.CREATE, error), model.state.value)
            model.askRestore(second)
            model.confirmRestore()
            assertEquals(BackupUiState.Failed(BackupOperation.RESTORE, error), model.state.value)
        }
    }

    @Test
    fun restoreNeedsConfirmationAndDismissingDoesNothing() {
        val model = backupModel()

        model.confirmRestore()
        model.askRestore(first)
        assertEquals(BackupUiState.ConfirmRestore(first), model.state.value)
        model.dismiss()
        assertTrue(gateway.restored.isEmpty())

        model.askRestore(second)
        model.confirmRestore()
        assertEquals(listOf(second), gateway.restored)
        assertEquals(BackupUiState.Succeeded(BackupOperation.RESTORE), model.state.value)
    }

    @Test
    fun cancellingBackupStopsItAndIgnoresLateProgress() {
        val model = backupModel()
        gateway.gate = CompletableDeferred()
        model.create(first)
        val staleProgress = gateway.progress

        model.cancel()

        assertEquals(1, gateway.cancelled)
        assertEquals(BackupUiState.Idle, model.state.value)
        gateway.gate = CompletableDeferred()
        model.create(second)
        staleProgress?.invoke(0.9f)
        assertEquals(BackupUiState.Running(BackupOperation.CREATE, 0f), model.state.value)
    }

    @Test
    fun cancelledBackupBlocksNewWorkUntilCleanupEnds() {
        val model = backupModel()
        gateway.gate = CompletableDeferred()
        val cleanup = CompletableDeferred<Unit>().also { gateway.cleanup = it }
        model.create(first)

        model.cancel()

        assertEquals(BackupUiState.Cancelling, model.state.value)
        model.create(second)
        model.askRestore(second)
        model.dismiss()
        assertEquals(BackupUiState.Cancelling, model.state.value)
        assertEquals(listOf(first), gateway.created)

        cleanup.complete(Unit)

        assertEquals(BackupUiState.Idle, model.state.value)
    }

    @Test
    fun workAndUnseenResultOutliveTheScreen() {
        val controller = BackupController(gateway, CoroutineScope(dispatcher))
        val gate = CompletableDeferred<Unit>().also { gateway.gate = it }
        val owner = ViewModelStore()
        BackupViewModel(controller, gateway.lastBackup).also { owner.put("b", it) }.apply {
            askRestore(first)
            confirmRestore()
        }

        owner.clear()
        val reopened = BackupViewModel(controller, gateway.lastBackup)

        assertEquals(BackupUiState.Running(BackupOperation.RESTORE, null), reopened.state.value)
        assertEquals(0, gateway.cancelled)
        gate.complete(Unit)
        assertEquals(BackupUiState.Succeeded(BackupOperation.RESTORE), reopened.state.value)
    }

    @Test
    fun runningRestoreCannotBeCancelledDismissedOrReplaced() {
        val model = backupModel()
        gateway.gate = CompletableDeferred()
        model.askRestore(first)
        model.confirmRestore()

        model.cancel()
        model.dismiss()
        model.create(second)
        model.askRestore(second)

        assertEquals(BackupUiState.Running(BackupOperation.RESTORE, null), model.state.value)
        assertEquals(0, gateway.cancelled)
        assertTrue(gateway.created.isEmpty())
    }

    @Test
    fun lastBackupFollowsGateway() =
        runTest(dispatcher) {
            val model = backupModel()
            assertEquals(LastBackup.Unknown, model.lastBackup.value)
            val job = launch { model.lastBackup.collect {} }
            gateway.lastBackup.value = LocalDate.of(2026, 12, 20)

            assertEquals(LastBackup.Known(LocalDate.of(2026, 12, 20)), model.lastBackup.value)
            job.cancel()
        }

    @Test
    fun themeWritesKeepTheUsersOrderOnAMultiThreadedScope() {
        val preference = FakeThemePreference()
        preference.writeDelay = { if (it == ThemeMode.DARK) 200L else 0L }
        val job = SupervisorJob()
        val model = AppearanceViewModel(preference, WriteQueue(CoroutineScope(Dispatchers.Default + job)))

        model.select(ThemeMode.DARK)
        model.select(ThemeMode.LIGHT)
        runBlocking { withTimeout(5_000) { while (job.children.any()) delay(10) } }

        assertEquals(ThemeMode.LIGHT, preference.mode.value)
    }

    @Test
    fun appearanceSavesChoiceAndReportsFailure() {
        val preference = FakeThemePreference()
        val model = AppearanceViewModel(preference, WriteQueue(CoroutineScope(dispatcher)))

        model.select(ThemeMode.DARK)
        assertEquals(ThemeMode.DARK, preference.mode.value)
        assertFalse(model.saveFailed.value)

        preference.fail = true
        model.select(ThemeMode.LIGHT)
        assertTrue(model.saveFailed.value)
        assertEquals(ThemeMode.DARK, preference.mode.value)
    }
}
