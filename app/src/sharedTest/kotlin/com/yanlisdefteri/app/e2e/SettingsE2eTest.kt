package com.yanlisdefteri.app.e2e

import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performScrollTo
import com.yanlisdefteri.app.testing.ui.ScreenAuditor
import com.yanlisdefteri.data.settings.ThemeMode
import org.junit.Assert.assertFalse
import com.yanlisdefteri.app.testing.seed.Seeded
import com.yanlisdefteri.app.testing.seed.Seed
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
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
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import java.io.IOException

private const val DARK_LUMINANCE = 0.5f
private const val HOME = "İlk yanlışını ekle"
private const val SETTINGS = "Yapay zekâ bağlantısı"

/** Ayarlar ekranı gerçek gezinme, DataStore ve sahte yapay zekâ sunucusuyla. */
@Suppress("TooManyFunctions") // Her test bir düğme ya da akıştır.
@RunWith(AndroidJUnit4::class)
@Seeded(Seed.EMPTY)
class SettingsE2eTest : SettingsE2eBase() {    private fun settings() = runBlocking { app.data.settings.settings.first() }

    @Test
    @Covers("AYR-01")
    fun backReturnsHome() {
        launchSettings()

        pressDescription("Geri")

        waitText(HOME)
        compose.onNodeWithText(SETTINGS).assertDoesNotExist()
    }

    @Test
    @Covers("AYR-02", "AYR-04")
    fun typedAddressAndModelSurviveLeavingAndRestartingTheScreen() {
        launchSettings()

        type("API adresi", "https://ornek.test/v1")
        type("Model", "ornek-model")
        pressDescription("Geri")
        waitText(HOME)
        waitUntil { settings().model == "ornek-model" }

        assertEquals("https://ornek.test/v1", settings().apiUrl)
        launchSettings()
        await(hasSetTextAction() and hasText("https://ornek.test/v1"))
        await(hasSetTextAction() and hasText("ornek-model"))
    }

    @Test
    @Covers("AKIS-02")
    fun typedConnectionIsTestedAgainstTheServerWithTheSameKeyAndModel() {
        FakeAiServer().use { server ->
            launchSettings()

            type("API adresi", server.baseUrl)
            type("API anahtarı", FakeAiServer.KEY)
            type("Model", FakeAiServer.MODEL)
            pressText("Dene")

            waitText("Bağlantı çalışıyor")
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
                app.data.settings.setConnection(server.baseUrl, FakeAiServer.MODEL)
                app.data.settings.setApiKey(FakeAiServer.KEY)
            }
            server.enqueue(AiReply(AiMode.DELAYED, delayMillis = 2_000), AiReply(AiMode.UNAUTHORIZED))
            launchSettings()

            pressText("Dene")
            waitText("Deneniyor")
            compose.onNodeWithText("Deneniyor").assertIsNotEnabled().performClick()
            waitText("Bağlantı çalışıyor")
            assertEquals(1, server.requests.size)

            pressText("Dene")
            waitText(AiError.Unauthorized.userMessage)
            assertEquals(2, server.requests.size)
        }
    }

    @Test
    @Covers("AYR-06")
    fun layoutRowOpensPaperSettings() {
        launchSettings()

        pressText("A4 düzeni")

        waitText("Kâğıt ayarları")
    }

    @Test
    @Covers("AYR-07")
    fun goalRowOpensTheGoalSetting() {
        launchSettings()

        pressText("Tekrar hedefi")

        waitText("Günde")
        compose.onNodeWithText(SETTINGS).assertDoesNotExist()
    }

    @Test
    @Covers("AYR-08")
    fun reportsRowOpensPastReports() {
        launchSettings()

        pressText("Haftalık karneler")

        waitText("Henüz karne yok")
    }

    @Test
    @Covers("AYR-14")
    fun retryReadsTheSavedConnectionAgain() {
        runBlocking { app.data.settings.setConnection("https://ornek.test/v1", "ornek-model") }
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
        override(
            "settingsDependencies",
            SettingsDependencies(
                store,
                real.connectionTester,
                real.themePreference,
                real.backupGateway,
                CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate),
                app.container.clock,
            ),
        )
        launchSettings()
        waitText("Kayıtlı bağlantı bilgileri okunamadı.")

        pressText("Yeniden dene")

        await(hasSetTextAction() and hasText("https://ornek.test/v1"))
        await(hasSetTextAction() and hasText("ornek-model"))
        compose.onNodeWithText("Kayıtlı bağlantı bilgileri okunamadı.").assertDoesNotExist()
    }

    @Test
    fun savedKeyIsNeverLoadedIntoTheField() {
        runBlocking { app.data.settings.setApiKey(FakeAiServer.KEY) }
        launchSettings()

        await(hasSetTextAction() and hasText("API anahtarı"))
        compose.onNodeWithText(FakeAiServer.KEY, substring = true).assertDoesNotExist()
        field("API anahtarı").assert(SemanticsMatcher.keyIsDefined(SemanticsProperties.Password))
    }

    /** AKIS-29'un yalnız koyu tema kısmıdır; döndürme ve büyük yazı burada denenmez. */
    @Test
    fun switchingToDarkKeepsTheTypedConnectionAndTheButtonsUsable() {
        runBlocking { app.container.themePreference.setMode(ThemeMode.LIGHT) }
        launchSettings()
        type("API adresi", "https://ornek.test/v1")
        type("Model", "ornek-model")
        assertFalse(dark())

        pressText("Koyu")
        waitUntil { dark() }

        field("API adresi").performScrollTo().assert(hasText("https://ornek.test/v1")).assertIsDisplayed()
        field("Model").performScrollTo().assert(hasText("ornek-model")).assertIsDisplayed()
        listOf("Dene", "A4 düzeni", "Tekrar hedefi", "Haftalık karneler", "Yedek al", "Yedekten geri yükle", "Koyu").forEach {
            compose
                .onNode(hasText(it) and hasClickAction())
                .performScrollTo()
                .assertIsDisplayed()
                .assertIsEnabled()
        }
        // Görünürlük ve 48 dp dokunma alanı bütün öğeler için koyu temada da aranır.
        val expected = (1..13).map { "AYR-%02d".format(it) }
        val fragments = (listOf(2, 3, 4) + (6..10)).map { "AYR-%02d".format(it) }.toSet()
        ScreenAuditor(compose, listOf("Ayarlar"), expected, fragmentCodes = fragments).audit()
    }

    // Sol kenar her zaman ekran zeminidir.
    private fun dark(): Boolean {
        compose.waitForIdle()
        val pixels = compose.onRoot().captureToImage().toPixelMap()
        return pixels[2, pixels.height / 2].luminance() < DARK_LUMINANCE
    }
}
