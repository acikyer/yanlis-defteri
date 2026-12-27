package com.yanlisdefteri.app.integration

import android.net.Uri
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.test.espresso.intent.rule.IntentsRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.yanlisdefteri.app.testing.Covers
import com.yanlisdefteri.app.testing.system.IntentStubs
import com.yanlisdefteri.app.testing.system.ShareSheet
import com.yanlisdefteri.app.widget.WidgetDestination
import com.yanlisdefteri.app.widget.widgetPendingIntent
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.io.DataInputStream
import java.io.File

/** Gerçek PdfDocument, sistem paylaşma penceresi ve widget niyetinin sistemden gönderilmesi. */
@RunWith(AndroidJUnit4::class)
class DeviceOutputTest {
    @get:Rule(order = 0)
    val compose = createEmptyComposeRule()

    @get:Rule(order = 1)
    val intents = IntentsRule()

    private val app by lazy { RealApp(compose) }

    @After
    fun tearDown() = app.close()

    private fun openReport() {
        app.seedNotebook()
        app.launch()
        app.openSettings()
        app.click("Haftalık karneler")
        app.tap("Bu hafta:")
        app.waitFor("Karneyi PDF yap")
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

        app.tap("PDF olarak paylaş")

        assertTrue(ShareSheet.isShown())
        assertEquals("%PDF", header(File(app.application.cacheDir, "shared/report/haftalik-karne-2026-12-21.pdf")))
        ShareSheet.dismiss()
    }

    @Test
    @Covers("WID-01")
    fun widgetIntentSentByTheSystemOpensCardMode() {
        app.seedNotebook()
        app.clock.moveTo("2026-12-24")

        widgetPendingIntent(app.application, WidgetDestination.REVIEW).send()

        app.waitFor("1 / 2")
        compose.onNodeWithText("Çözdüm").assertExists()
    }

    @Test
    @Covers("KRN-04")
    fun makingThePdfWritesARealPdfToTheChosenFile() {
        val target = File(app.application.cacheDir, "karne.pdf")
        IntentStubs.createDocument(Uri.fromFile(target))
        openReport()

        app.click("Karneyi PDF yap")

        app.waitFor("PDF kaydedildi.")
        assertEquals("%PDF", header(target))
    }
}
