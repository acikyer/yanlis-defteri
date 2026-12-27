package com.yanlisdefteri.app.e2e

import android.app.ActivityOptions
import android.app.PendingIntent
import android.content.Intent
import android.net.Uri
import android.os.Build
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.test.espresso.intent.Intents
import androidx.test.espresso.intent.rule.IntentsRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.runner.lifecycle.ActivityLifecycleMonitorRegistry
import androidx.test.runner.lifecycle.Stage
import com.yanlisdefteri.app.MainActivity
import com.yanlisdefteri.app.testing.Covers
import com.yanlisdefteri.app.testing.seed.Seed
import com.yanlisdefteri.app.testing.seed.Seeded
import com.yanlisdefteri.app.testing.system.IntentStubs
import com.yanlisdefteri.app.testing.system.ShareSheet
import com.yanlisdefteri.app.widget.WidgetDestination
import com.yanlisdefteri.app.widget.widgetPendingIntent
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.io.DataInputStream
import java.io.File

private const val COLD_START_MILLIS = 30_000L

/** Gerçek PdfDocument, sistem paylaşma penceresi ve widget niyetinin sistemden gönderilmesi. */
@RunWith(AndroidJUnit4::class)
@Seeded(Seed.EMPTY)
class DeviceOutputE2eTest : SettingsE2eBase() {
    @get:Rule(order = 2)
    val intents = IntentsRule()

    private fun openReport() {
        app.seedNotebook()
        launchSettings()
        pressText("Haftalık karneler")
        pressDescription("Bu hafta:")
        waitText("Karneyi PDF yap")
    }

    private fun header(file: File): String {
        val bytes = ByteArray(4)
        DataInputStream(file.inputStream()).use { it.readFully(bytes) }
        return String(bytes)
    }

    @Test
    @Covers("KRN-02")
    fun shareOpensTheSystemSheetWithTheReportPdf() {
        openReport()

        val pdf = File(application.cacheDir, "shared/report/haftalik-karne-${Weeks(app.today).thisMonday}.pdf")

        pressDescription("PDF olarak paylaş")

        // Pencereyi Compose etkisi açar; istek gönderilene kadar Compose ilerletilmeli.
        waitUntil { Intents.getIntents().any { it.action == Intent.ACTION_CHOOSER } }
        assertTrue(ShareSheet.isShown())
        assertEquals("%PDF", header(pdf))
        ShareSheet.dismiss()
    }

    @Test
    @Covers("WID-01")
    fun widgetIntentSentByTheSystemOpensCardMode() {
        // Tekrar dün yapılmış olsun ki bugün iki soru beklesin.
        app.seedNotebook(reviewedOn = app.today.minusDays(1))

        sendFromBackground(widgetPendingIntent(application, WidgetDestination.REVIEW))

        waitColdStart("1 / 2")
        compose.onNodeWithText("Çözdüm").assertExists()
    }

    @Test
    @Covers("WID-01")
    fun widgetIntentReusesTheOpenActivityForCardMode() {
        app.seedNotebook(reviewedOn = app.today.minusDays(1))
        launchSettings()
        val open = mainActivities().single()
        val launchIntent = open.intent

        sendFromBackground(widgetPendingIntent(application, WidgetDestination.REVIEW))

        try {
            waitText("1 / 2")
            assertSame(open, mainActivities().single())
        } finally {
            // ActivityScenario, niyeti değişen etkinliğin kapandığını görmez.
            InstrumentationRegistry.getInstrumentation().runOnMainSync { open.intent = launchIntent }
        }
    }

    /** Soğuk açılışta Compose kökü yokken arama hata verir; önce etkinlik, sonra içerik beklenir. */
    private fun waitColdStart(text: String) {
        compose.waitUntil(COLD_START_MILLIS) { mainActivities().isNotEmpty() }
        compose.waitUntil(COLD_START_MILLIS) {
            compose.onAllNodesWithText(text).fetchSemanticsNodes(atLeastOneRootRequired = false).isNotEmpty()
        }
    }

    /** Yok edilmemiş ana etkinlikler. */
    private fun mainActivities(): List<MainActivity> {
        var found = emptyList<MainActivity>()
        InstrumentationRegistry.getInstrumentation().runOnMainSync {
            val monitor = ActivityLifecycleMonitorRegistry.getInstance()
            found =
                Stage.entries
                    .filter { it != Stage.DESTROYED }
                    .flatMap { monitor.getActivitiesInStage(it) }
                    .filterIsInstance<MainActivity>()
        }
        return found
    }

    // Test süreci arka plandayken Android 14+ etkinlik başlatmayı ancak açık izinle yapar.
    private fun sendFromBackground(intent: PendingIntent) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.UPSIDE_DOWN_CAKE) return intent.send()
        val mode =
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.BAKLAVA) {
                ActivityOptions.MODE_BACKGROUND_ACTIVITY_START_ALLOW_ALWAYS
            } else {
                ActivityOptions.MODE_BACKGROUND_ACTIVITY_START_ALLOWED
            }
        intent.send(ActivityOptions.makeBasic().setPendingIntentBackgroundActivityStartMode(mode).toBundle())
    }

    @Test
    fun makingThePdfWritesARealPdfToTheChosenFile() {
        val target = File(application.cacheDir, "karne.pdf")
        IntentStubs.createDocument(Uri.fromFile(target))
        openReport()

        pressText("Karneyi PDF yap")

        waitText("PDF kaydedildi.")
        assertEquals("%PDF", header(target))
    }
}
