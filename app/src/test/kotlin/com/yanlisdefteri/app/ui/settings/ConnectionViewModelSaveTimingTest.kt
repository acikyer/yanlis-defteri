package com.yanlisdefteri.app.ui.settings

import androidx.lifecycle.ViewModelStore
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.yanlisdefteri.app.settings.ConnectionSettings
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/** Bağlantı yazarken değil, yalnız Dene, arka plan ve ekrandan çıkışta kaydedilir. */
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(AndroidJUnit4::class)
class ConnectionViewModelSaveTimingTest {
    private val dispatcher = StandardTestDispatcher()
    private val store = FakeConnectionStore(StoredConnection)

    @Before
    fun setUp() = Dispatchers.setMain(dispatcher)

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun TestScope.viewModel(): ConnectionViewModel =
        ConnectionViewModel(store, FakeConnectionTester(), WriteQueue(CoroutineScope(dispatcher))).also { runCurrent() }

    private fun run(body: suspend TestScope.() -> Unit) = runTest(dispatcher) { body() }

    @Test
    fun pausingWhileTypingSavesNothing() =
        run {
            val model = viewModel()
            model.onUrlChange("https://yarim")
            model.onKeyChange("yeni")
            advanceUntilIdle()

            assertTrue(store.saves.isEmpty())
            assertEquals(StoredConnection, store.data.value)
        }

    @Test
    fun testSavesTypedValuesExactlyOnce() =
        run {
            val model = viewModel()
            model.onModelChange("a")
            advanceUntilIdle()
            model.onModelChange("ab")
            model.test()
            advanceUntilIdle()
            model.flush()
            advanceUntilIdle()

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
}
