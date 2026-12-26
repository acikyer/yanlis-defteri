package com.yanlisdefteri.app.ui.settings

import android.net.Uri
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.yanlisdefteri.app.settings.BackupError
import com.yanlisdefteri.app.settings.BackupResult
import com.yanlisdefteri.app.settings.ThemeMode
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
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

    @Before
    fun setUp() = Dispatchers.setMain(dispatcher)

    @After
    fun tearDown() = Dispatchers.resetMain()

    @Test
    fun createReportsProgressThenSuccess() {
        val model = BackupViewModel(gateway)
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
        val model = BackupViewModel(gateway)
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
        val model = BackupViewModel(gateway)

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
        val model = BackupViewModel(gateway)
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
    fun runningRestoreCannotBeCancelledDismissedOrReplaced() {
        val model = BackupViewModel(gateway)
        gateway.gate = CompletableDeferred()
        model.askRestore(first)
        model.confirmRestore()

        model.cancel()
        model.dismiss()
        model.create(second)
        model.askRestore(second)

        assertEquals(BackupUiState.Running(BackupOperation.RESTORE), model.state.value)
        assertEquals(0, gateway.cancelled)
        assertTrue(gateway.created.isEmpty())
    }

    @Test
    fun lastBackupFollowsGateway() =
        runTest(dispatcher) {
            val model = BackupViewModel(gateway)
            val job = launch { model.lastBackup.collect {} }
            gateway.lastBackup.value = LocalDate.of(2026, 12, 20)

            assertEquals(LocalDate.of(2026, 12, 20), model.lastBackup.value)
            job.cancel()
        }

    @Test
    fun appearanceSavesChoiceAndReportsFailure() {
        val preference = FakeThemePreference()
        val model = AppearanceViewModel(preference, CoroutineScope(dispatcher))

        model.select(ThemeMode.DARK)
        assertEquals(ThemeMode.DARK, preference.mode.value)
        assertFalse(model.saveFailed.value)

        preference.fail = true
        model.select(ThemeMode.LIGHT)
        assertTrue(model.saveFailed.value)
        assertEquals(ThemeMode.DARK, preference.mode.value)
    }
}
