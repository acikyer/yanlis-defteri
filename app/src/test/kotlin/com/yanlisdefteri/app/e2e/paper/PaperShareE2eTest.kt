package com.yanlisdefteri.app.e2e.paper

import android.app.Activity
import android.content.ComponentName
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Bitmap
import android.graphics.Color
import android.net.Uri
import androidx.compose.ui.test.hasContentDescription
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.yanlisdefteri.app.testing.Covers
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import org.robolectric.shadows.ShadowSystemClock
import java.io.File
import java.time.Duration

private const val WHATSAPP = "com.whatsapp"
private const val TITLE_LOGO = "Logo"
private const val SETTLE_STEPS = 10
private const val SETTLE_STEP_MS = 50L

/** Sistem pencerelerine giden niyetler; telefonda karşılığı PaperOutputDeviceE2eTest'tedir. */
@RunWith(AndroidJUnit4::class)
class PaperShareE2eTest : PaperE2eTest() {
    private fun send(): Intent {
        // Ekran geçişi bitmeden gelen dokunuş düğmeye ulaşmayabilir.
        repeat(SETTLE_STEPS) {
            Thread.sleep(SETTLE_STEP_MS)
            compose.waitForIdle()
        }
        click("WhatsApp’la gönder")
        return checkNotNull(shadowOf(resumedActivity()).nextStartedActivity)
    }

    private fun assertCarries(
        send: Intent,
        file: File,
    ) {
        assertEquals(Intent.ACTION_SEND, send.action)
        assertEquals("application/pdf", send.type)
        assertTrue(send.flags and Intent.FLAG_GRANT_READ_URI_PERMISSION != 0)

        @Suppress("DEPRECATION")
        val uri = checkNotNull(send.getParcelableExtra<Uri>(Intent.EXTRA_STREAM))
        assertEquals("content", uri.scheme)
        val bytes = checkNotNull(context.contentResolver.openInputStream(uri)).use { it.readBytes() }
        assertArrayEquals(file.readBytes(), bytes)
    }

    private fun installWhatsApp() {
        val target = ComponentName(WHATSAPP, "$WHATSAPP.Share")
        shadowOf(context.packageManager).addActivityIfNotPresent(target)
        val filter = IntentFilter(Intent.ACTION_SEND).apply { addCategory(Intent.CATEGORY_DEFAULT) }
        filter.addDataType("application/pdf")
        shadowOf(context.packageManager).addIntentFilterForActivity(target, filter)
    }

    @Test
    @Covers("ONI-02")
    fun shareOpensTheChooserWithoutWhatsAppAndWhatsAppWhenInstalled() {
        openPaper(app.entries.take(2))
        val file = awaitNewPdf { click("Önizle") }

        val chooser = send()

        assertEquals(Intent.ACTION_CHOOSER, chooser.action)
        @Suppress("DEPRECATION")
        assertCarries(checkNotNull(chooser.getParcelableExtra(Intent.EXTRA_INTENT)), file)

        installWhatsApp()
        // Robolectric saati kendiliğinden ilerlemez; çift dokunuş koruması süresi elle geçirilir.
        ShadowSystemClock.advanceBy(Duration.ofSeconds(2))
        val direct = send()

        assertEquals(WHATSAPP, direct.`package`)
        assertCarries(direct, file)
    }

    private fun pickLogo() {
        click("Değiştir")
        val activity = shadowOf(resumedActivity())
        val request = checkNotNull(activity.nextStartedActivityForResult)
        val logo = File(context.cacheDir, "logo-source.png")
        val bitmap = Bitmap.createBitmap(120, 80, Bitmap.Config.ARGB_8888).apply { eraseColor(Color.RED) }
        logo.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
        compose.runOnUiThread {
            activity.receiveResult(request.intent, Activity.RESULT_OK, Intent().setData(Uri.fromFile(logo)))
        }
        waitDescription(TITLE_LOGO)
    }

    @Test
    @Covers("AYK-03", "AYK-11")
    fun pickedLogoIsShownPrintedAndCanBeRemoved() {
        openPaper(app.entries.take(1))
        openSettings()

        pickLogo()
        saveSettings()
        assertEquals(2, printed().images.size)

        reopenPaper(1)
        openSettings()
        waitDescription(TITLE_LOGO)
        scrollClick("Kaldır")
        waitUntil { !exists(hasContentDescription(TITLE_LOGO)) }
        absent("Kaldır")
        saveSettings()
        assertEquals(1, printed().images.size)
    }
}
