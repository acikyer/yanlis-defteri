package com.yanlisdefteri.app.e2e

import android.net.Uri
import androidx.compose.ui.test.onNodeWithText
import androidx.test.espresso.intent.rule.IntentsRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.yanlisdefteri.app.testing.Covers
import com.yanlisdefteri.app.testing.seed.Seed
import com.yanlisdefteri.app.testing.seed.Seeded
import com.yanlisdefteri.app.testing.system.IntentStubs
import com.yanlisdefteri.app.testing.system.ShareSheet
import com.yanlisdefteri.app.widget.WidgetDestination
import com.yanlisdefteri.app.widget.widgetPendingIntent
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.io.DataInputStream
import java.io.File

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

        pressDescription("PDF olarak paylaş")

        assertTrue(ShareSheet.isShown())
        assertEquals(
            "%PDF",
            header(File(application.cacheDir, "shared/report/haftalik-karne-${Weeks(app.today).thisMonday}.pdf")),
        )
        ShareSheet.dismiss()
    }

    @Test
    @Covers("WID-01")
    fun widgetIntentSentByTheSystemOpensCardMode() {
        // Tekrar dün yapılmış olsun ki bugün iki soru beklesin.
        app.seedNotebook(reviewedOn = app.today.minusDays(1))

        widgetPendingIntent(application, WidgetDestination.REVIEW).send()

        waitText("1 / 2")
        compose.onNodeWithText("Çözdüm").assertExists()
    }

    @Test
    @Covers("KRN-04")
    fun makingThePdfWritesARealPdfToTheChosenFile() {
        val target = File(application.cacheDir, "karne.pdf")
        IntentStubs.createDocument(Uri.fromFile(target))
        openReport()

        pressText("Karneyi PDF yap")

        waitText("PDF kaydedildi.")
        assertEquals("%PDF", header(target))
    }
}
