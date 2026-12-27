package com.yanlisdefteri.app.integration

import android.app.Activity
import android.app.Instrumentation
import android.content.Intent
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.test.espresso.intent.Intents
import androidx.test.espresso.intent.Intents.intending
import androidx.test.espresso.intent.matcher.IntentMatchers.hasAction
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.yanlisdefteri.app.testing.ai.FakeAiServer
import com.yanlisdefteri.app.testing.ui.DeadButtonProbe
import com.yanlisdefteri.app.testing.ui.ScreenAuditor
import com.yanlisdefteri.data.settings.ThemeMode
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

private const val LAST_WEEK_ROW = "14–20 Aralık, Geçen hafta: 3 yanlış, 0 çözülen"
private const val THIS_WEEK_ROW = "21–27 Aralık, Bu hafta: 0 yanlış, 1 çözülen"

/** Ayarlar ve karne ekranlarında listede olmayan, küçük ya da hiçbir şey yapmayan düğme kalmaz. */
@RunWith(AndroidJUnit4::class)
class ScreensAuditTest {
    @get:Rule(order = 0)
    val keyStore = FakeAndroidKeyStore()

    @get:Rule(order = 1)
    val compose = createEmptyComposeRule()

    private val app by lazy { RealApp(compose) }
    private val server = FakeAiServer()

    @Before
    fun setUp() {
        Intents.init()
        val cancelled = Instrumentation.ActivityResult(Activity.RESULT_CANCELED, null)
        listOf(Intent.ACTION_CREATE_DOCUMENT, Intent.ACTION_OPEN_DOCUMENT, Intent.ACTION_CHOOSER).forEach {
            intending(hasAction(it)).respondWith(cancelled)
        }
        app.seedNotebook()
        runBlocking {
            app.container.data.settings
                .setConnection(server.baseUrl, FakeAiServer.MODEL)
        }
    }

    @After
    fun tearDown() {
        Intents.release()
        app.close()
        server.close()
    }

    private fun openSettings() {
        runBlocking { app.container.themePreference.setMode(ThemeMode.SYSTEM) }
        app.launch()
        app.openSettings()
        listOf("İki sütun, karekod açık", "Günde 10 soru, bildirim 18.00", "Son karne 20 Aralık").forEach(app::waitFor)
        app.await(hasText(FakeAiServer.MODEL))
    }

    private fun openReports() {
        app.launch()
        app.openSettings()
        app.click("Haftalık karneler")
        app.await(hasContentDescription(LAST_WEEK_ROW))
    }

    private fun openReport() {
        openReports()
        app.tap(THIS_WEEK_ROW)
        app.waitFor("Karneyi PDF yap")
    }

    private fun code(number: Int) = "AYR-" + number.toString().padStart(2, '0')

    @Test
    fun settingsHasOnlyListedReachableElements() {
        openSettings()
        val expected = (1..13).map(::code)

        val result =
            ScreenAuditor(
                compose,
                listOf("Ayarlar"),
                expected,
                fragmentCodes = (listOf(2, 3, 4) + (6..10)).map(::code).toSet(),
            ).audit()

        assertEquals(expected, result.matched.map { it.code }.sorted())
    }

    @Test
    fun everySettingsButtonDoesSomething() {
        DeadButtonProbe(
            compose,
            open = ::openSettings,
            allowed = mapOf("Telefona uy" to "Seçili seçeneğe yeniden basmak bir şey değiştirmez"),
        ).probe()
    }

    @Test
    fun reportListHasOnlyListedElementsThatWork() {
        openReports()
        val weeks = mapOf("hafta" to setOf(THIS_WEEK_ROW, LAST_WEEK_ROW))

        ScreenAuditor(compose, listOf("Eski karneler"), listOf("KRL-01", "KRL-02"), weeks).audit()

        DeadButtonProbe(compose, open = ::openReports).probe()
    }

    @Test
    fun reportHasOnlyListedElementsThatWork() {
        openReport()
        val topics = mapOf("konu" to setOf("Üçgenler, 1 yanlış"))
        val expected = listOf("KRN-01", "KRN-02", "KRN-03", "KRN-04")

        ScreenAuditor(compose, listOf("Haftalık karne"), expected, topics).audit()

        DeadButtonProbe(compose, open = ::openReport).probe()
    }
}
