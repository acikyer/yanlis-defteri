package com.yanlisdefteri.app.e2e

import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.yanlisdefteri.app.testing.Covers
import com.yanlisdefteri.app.testing.seed.Seed
import com.yanlisdefteri.app.testing.seed.Seeded
import com.yanlisdefteri.core.model.MistakeReason
import com.yanlisdefteri.core.model.Subject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class FlowE2eTest : AppE2eTest() {
    @Test
    @Covers("AKIS-15")
    fun filterSearchSelectAndTagChangeOnlyWhatWasChosen() {
        val before = allStored()
        val math = app.entries.filter { it.subject == Subject.MATH }
        launchNotebook()

        tap("Süz")
        scrollClick("Matematik")
        click("${math.size} soruyu göster")
        assertListed(math)

        tap("Ara")
        waitDescription("Defterde ara")
        compose.onNode(hasSetTextAction()).performTextInput("üçgen")
        shown("1 soru bulundu. Ders, konu, kitap, test ve hata nedeninde arar.")
        tap("Geri")

        revealText("Sık liste")
        click("Sık liste")
        select(math[0])
        select(math[1])
        shown("2 soru seçili")
        click("Etiketle")
        scrollClick("Süre")
        scrollClick("Kitap")
        click("Yaprak Test C")
        click("2 soruya uygula")
        shown("2 soru güncellendi")

        val book = checkNotNull(stored(math[0]).bookId)
        assertEquals("Yaprak Test C", bookName(book))
        val selected = setOf(math[0].id, math[1].id)
        val expected =
            before.mapValues { (id, row) ->
                if (id in selected) row.copy(bookId = book, mistakeReason = MistakeReason.TIME) else row
            }
        assertEquals(expected, allStored())
    }

    @Test
    @Covers("AKIS-01")
    @Seeded(Seed.EMPTY)
    fun cleanInstallExplainsTheEmptyNotebookOnEveryTab() {
        launchHome()
        shown("İlk yanlışını ekle")
        shown("Fotoğrafını çek")

        tab("Defter")
        shown("Defterin boş")
        shown("Yanlış yaptığın soruların fotoğrafları burada toplanacak.")
        tab("Konular")
        shown("Bu derste henüz kayıt yok.")
        shown("3 ve üstü")
        tab("A4")
        shown("Kâğıtta soru yok")
        tap("Soru ekle")
        shown("Fotoğraf seç")
        shown("Fotoğraflarına izin ver")
        shown("İzin ver")
        tap("Geri")
        shown("Kâğıtta soru yok")
        tab("Ana ekran")
        shown("İlk yanlışını ekle")
        assertFalse(hasLeftApp())
    }

    private fun backFrom(
        open: () -> Unit,
        arrived: String,
        previous: String,
    ) {
        open()
        shown(arrived)
        systemBack()
        shown(previous)
        waitGone(arrived)
    }

    // AKIS-32'nin yalnız bu dosyaların ekranları; akış bütün ekranları istediği için kod yazılmadı.
    @Test
    fun systemBackReturnsToThePreviousScreenAndLeavesFromHome() {
        launchNotebook()
        val count = "6 soru"

        backFrom({ tap("Süz") }, "6 soruyu göster", count)
        backFrom({ tap("Ara") }, SEARCH_HINT, count)
        backFrom({ tap("Öğretmene sor listesi") }, "2 soru bekliyor", count)
        click("Sık liste")
        select(app.entries.first())
        shown("1 soru seçili")
        backFrom({ click("Etiketle") }, "1 soruyu etiketle", "1 soru seçili")

        // Seçim varken geri önce seçimi kaldırır.
        systemBack()
        waitGone("1 soru seçili")
        systemBack()
        shown("Süreli deneme")
        assertTrue(!hasLeftApp())
        systemBack()
        waitUntil { hasLeftApp() }
    }
}
