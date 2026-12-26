package com.yanlisdefteri.app.ui.settings

import androidx.lifecycle.ViewModelStore
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.yanlisdefteri.app.settings.ConnectionSettings
import com.yanlisdefteri.core.ai.AiError
import com.yanlisdefteri.core.ai.AiResult
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.io.IOException

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(AndroidJUnit4::class)
class ConnectionViewModelTest {
    private val dispatcher = StandardTestDispatcher()
    private val store = FakeConnectionStore(StoredConnection)
    private val tester = FakeConnectionTester()

    @Before
    fun setUp() = Dispatchers.setMain(dispatcher)

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun TestScope.viewModel(): ConnectionViewModel =
        ConnectionViewModel(store, tester, WriteQueue(CoroutineScope(dispatcher))).also { runCurrent() }

    private fun ConnectionViewModel.fields() = with(state.value) { Triple(apiUrl, model, hasSavedKey) }

    private val storedFields = Triple(TEST_URL, TEST_MODEL, true)

    private fun run(body: suspend TestScope.() -> Unit) = runTest(dispatcher) { body() }

    @Test
    fun loadsOnceAndLaterStoreChangesDoNotOverwriteFields() =
        run {
            val model = viewModel()
            store.data.value = ConnectionSettings("https://baska.test")
            advanceUntilIdle()

            assertEquals(storedFields, model.fields())
            assertNull(model.state.value.apiKey)
            assertTrue(store.saves.isEmpty())
        }

    @Test
    fun savesAfterShortDelayOnlyOnceForFastTyping() =
        run {
            val model = viewModel()
            model.onModelChange("a")
            advanceTimeBy(SAVE_DELAY_MILLIS - 1)
            model.onModelChange("ab")
            advanceTimeBy(SAVE_DELAY_MILLIS - 1)
            runCurrent()
            assertTrue(store.saves.isEmpty())

            advanceTimeBy(2)
            runCurrent()
            assertEquals(listOf(ConnectionSettings(TEST_URL, model = "ab")), store.saves)
        }

    @Test
    fun flushAndClearingTheViewModelWritePendingChange() =
        run {
            val model = viewModel()
            model.onModelChange("bir")
            model.flush()
            runCurrent()
            assertEquals("bir", store.data.value.model)

            val owner = ViewModelStore().apply { put("c", model) }
            model.onModelChange("iki")
            owner.clear()
            runCurrent()
            assertEquals("iki", store.data.value.model)
            assertEquals(2, store.saves.size)
        }

    @Test
    fun invalidAddressKeepsSavedAddressButSavesOtherFields() =
        run {
            val model = viewModel()
            model.onUrlChange("http://ornek.test")
            model.onKeyChange(" yeni ")
            advanceUntilIdle()

            assertTrue(model.state.value.urlInvalid)
            assertEquals("yeni", store.key)
            assertEquals(TEST_URL, store.data.value.apiUrl)
        }

    @Test
    fun addressIsTrimmedAndClearingEverythingSavesEmpty() =
        run {
            val model = viewModel()
            model.onUrlChange("  https://yeni.test/v1  ")
            advanceUntilIdle()
            assertEquals("https://yeni.test/v1", store.data.value.apiUrl)

            model.onUrlChange("")
            model.onKeyChange("")
            model.onModelChange("")
            advanceUntilIdle()
            assertEquals(ConnectionSettings(), store.data.value)
            assertNull(store.key)
        }

    @Test
    fun addressValidationRequiresHttpsAndHost() {
        assertTrue(isHttpsAddress("HTTPS://ornek.test"))
        listOf("http://ornek.test", "https://", "https:ornek", "ornek.test", "https://or nek.test").forEach {
            assertFalse(it, isHttpsAddress(it))
        }
    }

    @Test
    fun editsBeforeLoadingAreIgnored() =
        run {
            val model = ConnectionViewModel(store, tester, WriteQueue(CoroutineScope(dispatcher)))
            model.onModelChange("erken")
            advanceUntilIdle()

            assertEquals(storedFields, model.fields())
            assertNull(model.state.value.apiKey)
            assertTrue(store.saves.isEmpty())
        }

    @Test
    fun loadFailureLocksFieldsAndNeverOverwritesStoredValues() =
        run {
            store.failLoad = true
            val model = viewModel()

            assertEquals(StorageError.LOAD, model.state.value.storageError)
            assertFalse(model.state.value.loaded)
            model.onModelChange("m")
            model.test()
            model.flush()
            advanceUntilIdle()
            assertTrue(store.saves.isEmpty())
            assertEquals(0, tester.tests)
            assertEquals(StoredConnection, store.data.value)

            store.failLoad = false
            model.reload()
            advanceUntilIdle()
            assertEquals(storedFields, model.fields())
            assertNull(model.state.value.apiKey)
            assertNull(model.state.value.storageError)
        }

    @Test
    fun writeFailingDuringReloadDoesNotLeadToBlankWrite() =
        run {
            val model = viewModel()
            val gate = CompletableDeferred<Unit>()
            store.saveGate = gate
            store.failSave = true
            model.onModelChange("m")
            model.flush()
            runCurrent()

            store.failLoad = true
            model.reload()
            runCurrent()
            gate.complete(Unit)
            runCurrent()
            store.failSave = false
            model.flush()
            advanceUntilIdle()

            assertTrue(store.saves.isEmpty())
            assertEquals(StoredConnection, store.data.value)
            assertEquals(StorageError.LOAD, model.state.value.storageError)
        }

    @Test
    fun backgroundSaveResultIsAppliedOnlyOnMain() =
        run {
            val model = ConnectionViewModel(store, tester, WriteQueue(CoroutineScope(Dispatchers.Default)))
            runCurrent()
            store.failSave = true
            model.onModelChange("m")

            runBlocking { model.flush()?.join() }

            assertNull(model.state.value.storageError)
            runCurrent()
            assertEquals(StorageError.SAVE, model.state.value.storageError)
        }

    @Test
    fun writesKeepTheUsersOrderOnAMultiThreadedScope() =
        run {
            val model = ConnectionViewModel(store, tester, WriteQueue(CoroutineScope(Dispatchers.Default)))
            runCurrent()
            val typed = List(200) { "model-$it" }

            var last: Job? = null
            typed.forEach {
                model.onModelChange(it)
                last = model.flush()
            }
            runBlocking { last?.join() }

            assertEquals(typed, store.saves.map { it.model })
        }

    @Test
    fun saveFailureIsShownAndRetriedOnNextFlush() =
        run {
            val model = viewModel()
            store.failSave = true
            model.onModelChange("m")
            advanceUntilIdle()
            assertEquals(StorageError.SAVE, model.state.value.storageError)

            store.failSave = false
            model.flush()
            runCurrent()
            assertNull(model.state.value.storageError)
            assertEquals("m", store.data.value.model)
        }

    @Test
    fun testSavesPendingChangeThenReportsSuccess() =
        run {
            val model = viewModel()
            tester.gate = CompletableDeferred()
            model.onModelChange("yeni")
            model.test()
            model.test()
            assertEquals(ConnectionCheck.Running, model.state.value.check)
            runCurrent()
            assertEquals("yeni", store.data.value.model)
            assertEquals(1, tester.tests)

            tester.gate?.complete(Unit)
            runCurrent()
            assertEquals(ConnectionCheck.Success, model.state.value.check)
        }

    @Test
    fun everyErrorReachesTheState() =
        run {
            val model = viewModel()
            listOf(AiError.NoNetwork, AiError.Unauthorized, AiError.Server(500), AiError.NoVision).forEach { error ->
                tester.result = AiResult.Failure(error)
                model.test()
                advanceUntilIdle()
                assertEquals(ConnectionCheck.Failed(error), model.state.value.check)
            }
        }

    @Test
    fun unreadableSettingsDuringTestAreShownAsStorageError() =
        run {
            val model = viewModel()
            tester.failure = IOException("okunamadı")
            model.test()
            advanceUntilIdle()

            assertEquals(ConnectionCheck.Idle, model.state.value.check)
            assertEquals(StorageError.LOAD, model.state.value.storageError)
        }

    @Test
    fun failedSaveIsNotTestedWithTheOldConnection() =
        run {
            val model = viewModel()
            store.failSave = true
            model.onKeyChange("yeni")
            model.test()
            advanceUntilIdle()

            assertEquals(0, tester.tests)
            assertEquals(ConnectionCheck.Idle, model.state.value.check)
            assertEquals(StorageError.SAVE, model.state.value.storageError)
        }

    @Test
    fun invalidOrEmptyAddressIsNotTested() =
        run {
            val model = viewModel()
            listOf("", "http://ornek.test").forEach {
                model.onUrlChange(it)
                model.test()
                advanceUntilIdle()
            }
            assertEquals(0, tester.tests)
        }

    @Test
    fun savedKeyShowsAsDotsAndUntouchedKeyIsNeverWritten() =
        run {
            val model = viewModel()
            assertEquals(KEY_MASK, model.state.value.keyText)
            model.onKeyChange(KEY_MASK)
            model.onModelChange("baska")
            advanceUntilIdle()

            assertEquals(listOf(null), store.saves.map { it.apiKey })
            assertEquals(TEST_KEY, store.key)
        }

    @Test
    fun typingIntoTheDotsReplacesTheKeyAndLaterEditsDoNotRewriteIt() =
        run {
            val model = viewModel()
            model.onKeyChange(KEY_MASK.take(3) + "y" + KEY_MASK.drop(3))
            advanceUntilIdle()
            model.onModelChange("baska")
            advanceUntilIdle()

            assertEquals("y", model.state.value.keyText)
            assertEquals("y", store.key)
            assertEquals(listOf("y", null), store.saves.map { it.apiKey })
        }

    @Test
    fun deletingFromTheDotsRemovesTheSavedKey() =
        run {
            val model = viewModel()
            model.onKeyChange(KEY_MASK.dropLast(1))
            advanceUntilIdle()

            assertEquals("", model.state.value.keyText)
            assertNull(store.key)
        }

    @Test
    fun keysArrivingBeforeRecompositionNeverKeepTheDots() =
        run {
            val model = viewModel()

            model.onKeyChange(KEY_MASK + "a")
            model.onKeyChange(KEY_MASK + "ab")

            assertEquals("ab", model.state.value.apiKey)
        }

    @Test
    fun repeatedDeletesFromTheDotsLeaveTheFieldEmpty() =
        run {
            val model = viewModel()

            model.onKeyChange(KEY_MASK.dropLast(1))
            model.onKeyChange(KEY_MASK.dropLast(2))

            assertEquals("", model.state.value.apiKey)
        }

    @Test
    fun failedKeyWriteIsRetried() =
        run {
            val model = viewModel()
            store.failSave = true
            model.onKeyChange("yeni")
            advanceUntilIdle()
            store.failSave = false
            model.flush()
            advanceUntilIdle()

            assertEquals("yeni", store.key)
        }

    @Test
    fun editingAnyFieldClearsResult() =
        run {
            val model = viewModel()
            val edits = listOf(model::onUrlChange, model::onKeyChange, model::onModelChange)
            edits.forEachIndexed { index, edit ->
                model.test()
                advanceUntilIdle()
                assertEquals(ConnectionCheck.Success, model.state.value.check)
                edit("https://degisik$index.test")
                assertEquals(ConnectionCheck.Idle, model.state.value.check)
            }
        }

    @Test
    fun editingDuringTestCancelsItAndOldResultNeverAppears() =
        run {
            val model = viewModel()
            val gate = CompletableDeferred<Unit>()
            tester.gate = gate
            model.test()
            runCurrent()

            model.onKeyChange("degisti")
            runCurrent()
            assertEquals(1, tester.cancelled)
            gate.complete(Unit)
            advanceUntilIdle()
            assertEquals(ConnectionCheck.Idle, model.state.value.check)
        }

    @Test
    fun reloadDropsPendingEditAndReadsStoreAgain() =
        run {
            val model = viewModel()
            model.onModelChange("eski")
            store.data.value = ConnectionSettings(model = "yedekteki")
            model.reload()
            advanceUntilIdle()

            assertEquals("yedekteki", model.state.value.model)
            assertTrue(store.saves.isEmpty())
        }

    @Test
    fun secretsNeverAppearInText() {
        val text = "${ConnectionSettings(TEST_URL, TEST_KEY, TEST_MODEL)} ${ConnectionUiState(TEST_URL, TEST_KEY, TEST_MODEL)}"

        assertFalse(text.contains(TEST_KEY))
        assertFalse(text.contains(TEST_URL))
    }
}
