package com.yanlisdefteri.app.e2e.paper

import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Test
import org.junit.runner.RunWith

private const val SETTLE_STEPS = 10
private const val SETTLE_STEP_MS = 50L

/** Kâğıt ayarları ve önizlemede basınca hiçbir şey yapmayan düğme aranır. */
@RunWith(AndroidJUnit4::class)
class PaperDeadButtonTest : PaperE2eTest() {
    // Her basıştan önce sıra ve ayar ilk haline döner.
    private fun freshPaper() {
        resetData()
        val draft = app.container.paper.draft
        draft.retain(emptySet())
        openPaper(app.entries.take(2))
        settle()
    }

    // Küçük resimler ve otomatik başlık arka planda gelir; gelmeden yoklanırsa ekran durağan sayılmaz.
    private fun settle() =
        repeat(SETTLE_STEPS) {
            Thread.sleep(SETTLE_STEP_MS)
            compose.waitForIdle()
        }

    @Test
    fun paperSettings() {
        probe(emptyMap()) {
            freshPaper()
            openSettings()
            settle()
        }
    }

    @Test
    fun preview() {
        val print = "Yazdır" to "Robolectric'te yazdırma hizmeti yok, sistem ekranı açılmaz; ONI-03 telefon testi doğrular"
        val images = "Görsel" to "Robolectric PDF sayfasını çizemez; ONI-05 telefon testi doğrular"

        probe(mapOf(print, images)) {
            freshPaper()
            awaitNewPdf { click("Önizle") }
        }
    }
}
