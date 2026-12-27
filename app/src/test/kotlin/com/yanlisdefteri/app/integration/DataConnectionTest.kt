package com.yanlisdefteri.app.integration

import android.app.Application
import android.content.Context
import android.os.Looper
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.yanlisdefteri.app.settings.ConnectionSettings
import com.yanlisdefteri.app.settings.DataConnectionStore
import com.yanlisdefteri.app.settings.VisionConnectionTester
import com.yanlisdefteri.app.ui.settings.ConnectionViewModel
import com.yanlisdefteri.app.ui.settings.KEY_MASK
import com.yanlisdefteri.app.ui.settings.WriteQueue
import com.yanlisdefteri.core.ai.AiError
import com.yanlisdefteri.core.ai.AiResult
import com.yanlisdefteri.data.settings.SettingsRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import mockwebserver3.SocketEffect
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import java.io.IOException
import java.security.ProviderException
import java.util.concurrent.TimeUnit

private const val URL = "https://ornek.test/v1"
private const val KEY = "uydurma-anahtar"

@RunWith(AndroidJUnit4::class)
@Config(application = Application::class)
class DataConnectionTest {
    @get:Rule
    val keyStore = FakeAndroidKeyStore()

    private val data = testData(ApplicationProvider.getApplicationContext<Context>(), MovableClock())
    private val store = DataConnectionStore(data.settings)
    private val tester = VisionConnectionTester(data.settings, allowInsecureLocalhost = true)

    private fun configure(url: String = URL) =
        runBlocking {
            data.settings.setConnection(url, "ornek-model")
            data.settings.setApiKey(KEY)
        }

    private fun storedKey() = runBlocking { data.settings.aiSettings()?.apiKey }

    private fun loadedModel(): ConnectionViewModel {
        val model = ConnectionViewModel(store, tester, WriteQueue(CoroutineScope(Dispatchers.IO)))
        awaitTrue { model.state.value.loaded }
        return model
    }

    private fun ConnectionViewModel.write() = runBlocking { flush()?.join() }

    @Test
    fun keyIsNeverReadBackAndSurvivesOtherEdits() {
        configure()
        val model = loadedModel()
        assertNull(model.state.value.apiKey)
        assertEquals(KEY_MASK, model.state.value.keyText)

        model.onModelChange("baska-model")
        model.write()

        assertEquals(KEY, storedKey())
        assertEquals("baska-model", runBlocking { data.settings.aiSettings() }?.model)
        assertNull(runBlocking { store.settings.first() }.apiKey)
    }

    @Test
    fun typedKeyReplacesAndEmptiedFieldDeletesTheStoredKey() {
        configure()
        val model = loadedModel()

        model.onKeyChange(KEY_MASK + "yeni")
        model.write()
        assertEquals("yeni", storedKey())

        model.onKeyChange("")
        model.write()
        assertEquals("", storedKey())
        assertFalse(runBlocking { store.settings.first() }.hasApiKey)
    }

    @Test
    fun testSendsTheStoredKeyAndAcceptsAModelThatSeesTheImage() {
        MockWebServer().use { server ->
            server.start()
            server.enqueue(MockResponse(body = """{"choices":[{"message":{"content":"Kırmızı"}}]}"""))
            configure("http://localhost:${server.port}/v1")

            assertEquals(AiResult.Success(Unit), runBlocking { tester.test() })

            val request = server.takeRequest()
            assertEquals("Bearer $KEY", request.headers["Authorization"])
            assertEquals("/v1/chat/completions", request.url.encodedPath)
        }
    }

    @Test
    fun serverRejectionAndMissingSettingsBecomeErrors() {
        assertEquals(AiResult.Failure(AiError.InvalidSettings), runBlocking { tester.test() })
        MockWebServer().use { server ->
            server.start()
            server.enqueue(MockResponse(code = 401))
            configure("http://localhost:${server.port}/v1")

            assertEquals(AiResult.Failure(AiError.Unauthorized), runBlocking { tester.test() })
        }
    }

    @Test
    fun failedKeyEncryptionNeverPairsTheOldKeyWithTheNewAddress() {
        configure()
        val failing =
            object : SettingsRepository by data.settings {
                override suspend fun setApiKey(apiKey: String) {
                    if (apiKey.isNotEmpty()) throw ProviderException("şifrelenemedi")
                    data.settings.setApiKey(apiKey)
                }
            }
        val changed = ConnectionSettings("https://yeni.ornek.test/v1", "yeni-anahtar", "ornek-model")

        assertThrows(IOException::class.java) { runBlocking { DataConnectionStore(failing).save(changed) } }

        val stored = runBlocking { checkNotNull(data.settings.aiSettings()) }
        assertEquals(changed.apiUrl, stored.baseUrl)
        assertEquals("", stored.apiKey)
    }

    @Test
    fun everyRealChangeAnnouncesExactlyOnce() {
        configure()
        var announced = 0
        val observed = DataConnectionStore(data.settings) { announced++ }
        val changes =
            listOf(
                ConnectionSettings("https://yeni.ornek.test/v1", model = "ornek-model"),
                ConnectionSettings("https://yeni.ornek.test/v1", model = "baska-model"),
                ConnectionSettings("https://yeni.ornek.test/v1", "yeni-anahtar", "baska-model"),
                ConnectionSettings("https://yeni.ornek.test/v1", "", "baska-model"),
            )

        changes.forEachIndexed { index, change ->
            runBlocking { observed.save(change) }
            assertEquals(index + 1, announced)
        }
    }

    @Test
    fun unchangedSaveAnnouncesNothing() {
        configure()
        var announced = 0
        val observed = DataConnectionStore(data.settings) { announced++ }

        runBlocking {
            observed.save(ConnectionSettings(URL, model = "ornek-model"))
            observed.save(ConnectionSettings(" $URL ", " $KEY ", " ornek-model "))
        }

        assertEquals(0, announced)
        assertEquals(KEY, storedKey())
    }

    @Test
    fun failedSaveAnnouncesNothing() {
        configure()
        var announced = 0
        val failing =
            object : SettingsRepository by data.settings {
                override suspend fun setConnection(
                    apiUrl: String,
                    model: String,
                ) = throw IOException("yazılamadı")
            }
        val observed = DataConnectionStore(failing) { announced++ }

        assertThrows(IOException::class.java) {
            runBlocking { observed.save(ConnectionSettings(URL, model = "baska-model")) }
        }

        assertEquals(0, announced)
    }

    @Test
    fun failedSchedulingDoesNotFailTheSave() {
        configure()
        val observed = DataConnectionStore(data.settings) { error("zamanlayıcı") }

        runBlocking { observed.save(ConnectionSettings(URL, model = "baska-model")) }

        assertEquals("baska-model", runBlocking { data.settings.aiSettings() }?.model)
    }

    @Test
    fun cancellationWhileSchedulingIsNotSwallowed() {
        configure()
        val observed = DataConnectionStore(data.settings) { throw CancellationException("iptal") }

        assertThrows(CancellationException::class.java) {
            runBlocking { observed.save(ConnectionSettings(URL, model = "baska-model")) }
        }
    }

    @Test
    fun settingsAreReadAwayFromTheMainThread() {
        var reader: Thread? = null
        val watched =
            object : SettingsRepository by data.settings {
                override val settings = data.settings.settings.onEach { reader = Thread.currentThread() }
            }

        runBlocking { DataConnectionStore(watched).settings.first() }

        assertNotEquals(Looper.getMainLooper().thread, checkNotNull(reader))
    }

    @Test
    fun cancellingAHangingTestEndsPromptly() {
        MockWebServer().use { server ->
            server.start()
            server.enqueue(MockResponse.Builder().onResponseStart(SocketEffect.Stall).build())
            configure("http://localhost:${server.port}/v1")
            var finished = false

            runBlocking {
                val job =
                    launch(Dispatchers.Default) {
                        tester.test()
                        finished = true
                    }
                assertNotNull(server.takeRequest(5, TimeUnit.SECONDS))
                withTimeout(5_000) { job.cancelAndJoin() }
            }

            assertFalse(finished)
        }
    }
}
