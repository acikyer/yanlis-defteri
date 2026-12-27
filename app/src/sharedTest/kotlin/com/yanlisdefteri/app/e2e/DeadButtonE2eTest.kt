package com.yanlisdefteri.app.e2e

import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.yanlisdefteri.app.testing.ui.DeadButtonProbe
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

private const val REACTION_MILLIS = 300L
private const val NOT_BUILT = "Hedef ekran uygulamada henüz yok; basınca uygulama kapanır"
private const val STAYS_SELECTED = "Zaten seçili olan seçili kalır"

/** Her ekranda basınca hiçbir şey yapmayan düğme aranır. */
@RunWith(AndroidJUnit4::class)
class DeadButtonE2eTest : AppE2eTest() {
    private fun probe(
        allowed: Map<String, String>,
        open: () -> Unit,
    ) {
        val pressed = DeadButtonProbe(compose, open, allowed, waitMillis = REACTION_MILLIS).probe()

        assertTrue("Hiçbir düğmeye basılmadı", pressed.isNotEmpty())
    }

    private fun questionRows(open: () -> Unit): Map<String, String> {
        open()
        val names = compose.clickableNamesStartingWith(app.entries.map(::name).toSet())
        return names.associateWith { NOT_BUILT }
    }

    @Test
    fun home() {
        val missing = listOf("Ayarlar", "Fotoğraf çek", "Galeri", "Soru ekle").associateWith { NOT_BUILT }

        probe(missing + ("Ana ekran" to STAYS_SELECTED), ::launchHome)
    }

    @Test
    fun notebook() {
        val open = {
            launchNotebook()
            // Geniş kartın adı görsel yüklenince değiştiği için sık liste yoklanır.
            click("Sık liste")
            click("Matematik 3")
            waitText("3 soru gösteriliyor, toplam 6")
            select(app.entries.first())
            waitText("1 soru seçili")
        }

        probe(
            questionRows(open) +
                mapOf(
                    "Soru ekle" to NOT_BUILT,
                    "Defter" to STAYS_SELECTED,
                    "Matematik 3" to STAYS_SELECTED,
                    "Sık liste" to STAYS_SELECTED,
                ),
            open,
        )
    }

    private fun openFilter() {
        launchNotebook()
        tap("Süz")
        scrollClick("Matematik")
        scrollClick("Bu ay")
        waitText("3 soruyu göster")
    }

    @Test
    fun filter() = probe(mapOf("Bu ay" to STAYS_SELECTED), ::openFilter)

    @Test
    fun selectionSheet() {
        val open = {
            launchNotebook()
            tap("Süz")
            click("Konu")
            waitText("Tamam")
        }
        // Yoklayıcı pencerenin arkasındaki süzme düğmelerine de basar; onları süzme yoklaması denetler.
        val behind = listOf("Temizle", "Konu, Hepsi", "Hepsi").associateWith { "Açık alt sayfanın arkasında" }

        probe(behind, open)
    }

    @Test
    fun search() {
        val open = {
            launchNotebook()
            tap("Ara")
            waitDescription("Defterde ara")
            compose.onNode(hasSetTextAction()).performTextInput("matematik")
            waitText("3 soru bulundu. Ders, konu, kitap, test ve hata nedeninde arar.")
        }

        probe(questionRows(open), open)
    }

    @Test
    fun bulkTagging() {
        val open = {
            resetData()
            launchNotebook()
            click("Sık liste")
            select(app.entries[0])
            waitText("1 soru seçili")
            click("Etiketle")
            scrollClick("Fen")
        }

        probe(emptyMap(), open)
    }

    @Test
    fun teacherList() {
        val open = {
            resetData()
            launchNotebook()
            tap("Öğretmene sor listesi")
            waitText("2 soru bekliyor")
            compose.onAllNodesWithText("Soruldu").onFirst().performClick()
            waitText("1 soru bekliyor")
            waitText("Geri al")
        }
        val preview = "1 soruyu PDF yapıp gönder" to "Robolectric önizlemenin PDF sayfasını çizemez; OGR-04 testi doğrular"

        probe(questionRows(open) + preview, open)
    }
}
