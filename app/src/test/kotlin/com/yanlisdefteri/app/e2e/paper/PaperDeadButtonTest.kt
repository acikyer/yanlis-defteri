package com.yanlisdefteri.app.e2e.paper // kural-muaf(KT_EMPTY_TEST): assert AppE2eTest.probe içindedir

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.yanlisdefteri.data.settings.SheetPreferences
import kotlinx.coroutines.runBlocking
import org.junit.Test
import org.junit.runner.RunWith

private const val STAYS_SELECTED = "Zaten seçili olan seçili kalır"

// Alt menüdeki aynı adlı düğme GalleryRoute kayıtlı olmadığı için uygulamayı kapatır; DeadButtonE2eTest rota gelince düşer.
private const val NOT_BUILT = "Hedef ekran uygulamada henüz yok; basınca uygulama kapanır"
private const val SETTLE_STEPS = 10
private const val SETTLE_STEP_MS = 50L

/** A4, kâğıt ayarları ve önizlemede basınca hiçbir şey yapmayan düğme aranır. */
@RunWith(AndroidJUnit4::class)
class PaperDeadButtonTest : PaperE2eTest() {
    // Her basıştan önce sıra ve ayar ilk haline döner.
    private fun freshPaper() {
        resetData()
        // Şablon ve karekod seçimi ayarlara yazılır; her basıştan önce varsayılana döner.
        runBlocking { app.data.settings.updatePreferences { it.copy(sheet = SheetPreferences()) } }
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
    fun paper() {
        probe(
            mapOf(
                "İki sütun" to STAYS_SELECTED,
                "A4" to "Açık sekmeye yeniden basmak bir şey değiştirmez",
                "Soru ekle" to NOT_BUILT,
            ),
            ::freshPaper,
        )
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
