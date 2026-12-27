package com.yanlisdefteri.app.integration

import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextReplacement
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.yanlisdefteri.app.settings.ConnectionStore
import com.yanlisdefteri.app.testing.Covers
import com.yanlisdefteri.app.testing.ai.AiMode
import com.yanlisdefteri.app.testing.ai.AiReply
import com.yanlisdefteri.app.testing.ai.AiRequestKind
import com.yanlisdefteri.app.testing.ai.FakeAiServer
import com.yanlisdefteri.app.ui.settings.SettingsDependencies
import com.yanlisdefteri.core.ai.AiError
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.io.IOException

private const val HOME = "İlk yanlışını ekle"
private const val SETTINGS = "Yapay zekâ bağlantısı"

/** Ayarlar ekranı gerçek gezinme, DataStore ve sahte yapay zekâ sunucusuyla. */
@Suppress("TooManyFunctions") // Her test bir düğme ya da akıştır.
@RunWith(AndroidJUnit4::class)
class SettingsAppTest {
    @get:Rule(order = 0)
    val keyStore = FakeAndroidKeyStore()

    @get:Rule(order = 1)
    val compose = createEmptyComposeRule()

    private val app by lazy { RealApp(compose) }
    private val data get() = app.container.data

    @After
    fun tearDown() = app.close()

    private fun open() {
        app.launch()
        app.openSettings()
    }

    private fun field(label: String) = compose.onNode(hasSetTextAction() and hasText(label))

    private fun type(
        label: String,
        value: String,
    ) {
        // Alan, bağlantı bilgileri okunana kadar yazı kabul etmez.
        app.await(hasSetTextAction() and hasText(label))
        field(label).performScrollTo().performClick()
        field(label).performTextReplacement(value)
    }

    private fun settings() = runBlocking { data.settings.settings.first() }

    @Test
    @Covers("AYR-01")
    fun backReturnsHome() {
        open()

        app.tap("Geri")

        app.waitFor(HOME)
        compose.onNodeWithText(SETTINGS).assertDoesNotExist()
    }

    @Test
    @Covers("AYR-02", "AYR-04")
    fun typedAddressAndModelSurviveLeavingAndRestartingTheScreen() {
        open()

        type("API adresi", "https://ornek.test/v1")
        type("Model", "ornek-model")
        app.tap("Geri")
        app.waitFor(HOME)
        app.waitUntil { settings().model == "ornek-model" }

        assertEquals("https://ornek.test/v1", settings().apiUrl)
        open()
        app.await(hasSetTextAction() and hasText("https://ornek.test/v1"))
        app.await(hasSetTextAction() and hasText("ornek-model"))
    }

    @Test
    @Covers("AKIS-02")
    fun typedConnectionIsTestedAgainstTheServerWithTheSameKeyAndModel() {
        FakeAiServer().use { server ->
            open()

            type("API adresi", server.baseUrl)
            type("API anahtarı", FakeAiServer.KEY)
            type("Model", FakeAiServer.MODEL)
            app.click("Dene")

            app.waitFor("Bağlantı çalışıyor")
            val request = server.requests.single()
            assertEquals(AiRequestKind.CONNECTION_TEST, request.kind)
            assertEquals("Bearer ${FakeAiServer.KEY}", request.authorization)
            assertEquals(FakeAiServer.MODEL, request.model)
        }
    }

    @Test
    @Covers("AYR-05")
    fun testShowsTheReasonAndSendsNothingTwiceWhileRunning() {
        FakeAiServer().use { server ->
            runBlocking {
                data.settings.setConnection(server.baseUrl, FakeAiServer.MODEL)
                data.settings.setApiKey(FakeAiServer.KEY)
            }
            server.enqueue(AiReply(AiMode.DELAYED, delayMillis = 2_000), AiReply(AiMode.UNAUTHORIZED))
            open()

            app.click("Dene")
            app.waitFor("Deneniyor")
            compose.onNodeWithText("Deneniyor").assertIsNotEnabled().performClick()
            app.waitFor("Bağlantı çalışıyor")
            assertEquals(1, server.requests.size)

            app.click("Dene")
            app.waitFor(AiError.Unauthorized.userMessage)
            assertEquals(2, server.requests.size)
        }
    }

    @Test
    @Covers("AYR-06")
    fun layoutRowOpensPaperSettings() {
        open()

        app.click("A4 düzeni")

        app.waitFor("Kâğıt ayarları")
    }

    @Test
    @Covers("AYR-07")
    fun goalRowOpensTheGoalSetting() {
        open()

        app.click("Tekrar hedefi")

        app.waitFor("Günde")
        compose.onNodeWithText(SETTINGS).assertDoesNotExist()
    }

    @Test
    @Covers("AYR-08")
    fun reportsRowOpensPastReports() {
        open()

        app.click("Haftalık karneler")

        app.waitFor("Henüz karne yok")
    }

    @Test
    @Covers("AYR-14")
    fun retryReadsTheSavedConnectionAgain() {
        runBlocking { data.settings.setConnection("https://ornek.test/v1", "ornek-model") }
        val real = app.container.settingsDependencies
        var reads = 0
        val store =
            object : ConnectionStore by real.connectionStore {
                override val settings =
                    flow {
                        if (reads++ == 0) throw IOException("okunamadı")
                        emit(
                            real.connectionStore.settings
                                .first(),
                        )
                    }
            }
        app.override(
            "settingsDependencies",
            SettingsDependencies(
                store,
                real.connectionTester,
                real.themePreference,
                real.backupGateway,
                CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate),
                app.clock,
            ),
        )
        open()
        app.waitFor("Kayıtlı bağlantı bilgileri okunamadı.")

        app.click("Yeniden dene")

        app.await(hasSetTextAction() and hasText("https://ornek.test/v1"))
        app.await(hasSetTextAction() and hasText("ornek-model"))
        compose.onNodeWithText("Kayıtlı bağlantı bilgileri okunamadı.").assertDoesNotExist()
    }

    @Test
    fun savedKeyIsNeverLoadedIntoTheField() {
        runBlocking { data.settings.setApiKey(FakeAiServer.KEY) }
        open()

        app.await(hasSetTextAction() and hasText("API anahtarı"))
        compose.onNodeWithText(FakeAiServer.KEY, substring = true).assertDoesNotExist()
        field("API anahtarı").assert(SemanticsMatcher.keyIsDefined(SemanticsProperties.Password))
    }
}
