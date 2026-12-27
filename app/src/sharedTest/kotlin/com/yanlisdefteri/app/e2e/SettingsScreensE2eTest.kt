package com.yanlisdefteri.app.e2e

import android.app.Activity
import android.app.Instrumentation
import android.content.Intent
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.test.espresso.intent.Intents
import androidx.test.espresso.intent.Intents.intending
import androidx.test.espresso.intent.matcher.IntentMatchers.hasAction
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.yanlisdefteri.app.testing.ai.FakeAiServer
import com.yanlisdefteri.app.testing.seed.Seed
import com.yanlisdefteri.app.testing.seed.Seeded
import com.yanlisdefteri.app.testing.ui.ScreenAuditor
import com.yanlisdefteri.data.settings.ThemeMode
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate

// Liste satırı, hafta başka yılda bitiyorsa yılı yazar.
private fun rowRange(
    monday: LocalDate,
    today: LocalDate,
) = rangeText(monday, withYear = monday.plusDays(6).year != today.year)

/** Dolu ayar ve karne ekranlarını açar. */
abstract class SettingsScreensBase : SettingsE2eBase() {
    private val server = FakeAiServer()
    protected val weeks get() = Weeks(app.today)
    protected val lastWeekRow get() = "${rowRange(weeks.lastMonday, app.today)}, Geçen hafta: 3 yanlış, 0 çözülen"
    protected val thisWeekRow get() = "${rowRange(weeks.thisMonday, app.today)}, Bu hafta: 0 yanlış, 1 çözülen"

    @Before
    fun setUp() {
        Intents.init()
        val cancelled = Instrumentation.ActivityResult(Activity.RESULT_CANCELED, null)
        listOf(Intent.ACTION_CREATE_DOCUMENT, Intent.ACTION_OPEN_DOCUMENT, Intent.ACTION_CHOOSER).forEach {
            intending(hasAction(it)).respondWith(cancelled)
        }
        app.seedNotebook()
        runBlocking {
            app.data.settings
                .setConnection(server.baseUrl, FakeAiServer.MODEL)
        }
    }

    @After
    fun tearDown() {
        Intents.release()
        server.close()
    }

    protected fun openFullSettings() {
        runBlocking { app.container.themePreference.setMode(ThemeMode.SYSTEM) }
        launchSettings()
        val report = "Son karne ${dayText(weeks.lastSunday, app.today)}"
        listOf("İki sütun, karekod açık", "Günde 10 soru, bildirim 18.00", report).forEach(::waitText)
        await(hasText(FakeAiServer.MODEL))
    }

    protected fun openReports() {
        launchSettings()
        pressText("Haftalık karneler")
        // Kısa ekranda tembel liste satırı kaydırılmadan kurmaz.
        await(hasScrollToNodeAction())
        await(hasContentDescription("yanlış", substring = true))
        compose.waitForIdle()
        compose.onNode(hasScrollToNodeAction()).performScrollToNode(hasContentDescription(lastWeekRow))
    }

    protected fun openReport() {
        openReports()
        compose.onNode(hasScrollToNodeAction()).performScrollToNode(hasContentDescription(thisWeekRow))
        pressDescription(thisWeekRow)
        waitText("Karneyi PDF yap")
    }
}

/** Ayarlar ve karne ekranlarında listede olmayan ya da küçük düğme kalmaz. */
@RunWith(AndroidJUnit4::class)
@Seeded(Seed.EMPTY)
open class SettingsScreensE2eTest : SettingsScreensBase() {
    private fun code(number: Int) = "AYR-" + number.toString().padStart(2, '0')

    @Test
    fun settingsHasOnlyListedReachableElements() {
        openFullSettings()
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
    fun reportListHasOnlyListedReachableElements() {
        openReports()
        val rows = mapOf("hafta" to setOf(thisWeekRow, lastWeekRow))

        ScreenAuditor(compose, listOf("Eski karneler"), listOf("KRL-01", "KRL-02"), rows).audit()
    }

    @Test
    fun reportHasOnlyListedReachableElements() {
        openReport()
        val topics = mapOf("konu" to setOf("Üçgenler, 1 yanlış"))
        val expected = listOf("KRN-01", "KRN-02", "KRN-03", "KRN-04")

        ScreenAuditor(compose, listOf("Haftalık karne"), expected, topics).audit()
    }
}
