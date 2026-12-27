package com.yanlisdefteri.app.e2e.correction // kural-muaf(KT_EMPTY_TEST): assert ComposeTestRule.probeOnce içindedir

import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

private val INFO_ROWS =
    listOf(
        "Paylaş",
        "Görseli düzelt",
        "Ders, Matematik",
        "Konu, Üçgenler",
        "Soru tipi, Şekil",
        "Zorluk, Orta, Kontrol et",
        "Kitap, Matematik soru bankası",
        "Test, 62",
        "Soru no, 7",
        "Bilgi eksiği",
        "İşlem hatası",
        "Dikkatsizlik",
        "Yanlış anlama",
        "Süre",
        "Öğretmene sor",
        "Soruyu sil",
        "Kaydet",
    )

// Soru bilgisi ekranının kendi düğmeleri.
private val BEHIND = INFO_ROWS + "Geri" + "Çözümü ekle"

@RunWith(AndroidJUnit4::class)
class InfoProbeTest {
    @get:Rule
    val compose = createComposeRule()

    private fun probe(
        screens: InfoScreens,
        skipped: Map<Skip, List<String>>,
        pressed: List<String>,
    ) = assertEquals(pressed.sorted(), compose.pressOnce(screens::open, skipped))

    private fun behindDialog() = mapOf(Skip.BEHIND_DIALOG to BEHIND)

    @Test
    fun info() {
        val rows = INFO_ROWS.dropLast(2)
        probe(compose.plainInfo(), emptyMap(), listOf("Geri") + rows + "Çözümü ekle" + INFO_ROWS.takeLast(2))
    }

    @Test
    fun infoWithSolution() = probe(compose.solvedInfo(), mapOf(Skip.OTHER_STATE to INFO_ROWS + "Geri"), listOf("Çözümü gör"))

    @Test
    fun infoWithDuplicate() = probe(compose.duplicateInfo(), otherState(BEHIND), listOf("Bu soru defterde zaten var"))

    @Test
    fun deleteConfirmation() = probe(compose.deleteDialog(), behindDialog(), listOf("Sil", "Vazgeç"))

    @Test
    fun discardConfirmation() = probe(compose.discardDialog(), behindDialog(), listOf("Kaydetmeden çık", "Vazgeç"))

    @Test
    fun solutionSourceDialog() =
        probe(compose.sourceDialog(), behindDialog(), listOf("Fotoğraf çek", "Galeriden seç", "Vazgeç"))

    // Görüntüleyicinin "Geri" düğmesi taransın diye arkadaki aynı adlı düğme de basılır.
    @Test
    fun solutionViewer() =
        probe(
            compose.solutionViewer(),
            mapOf(Skip.BEHIND_DIALOG to INFO_ROWS + "Çözümü gör"),
            listOf("Geri", "Geri", "Çözümü değiştir", "Çözümü sil"),
        )

    @Test
    fun removeSolutionConfirmation() =
        probe(
            compose.removeSolutionDialog(),
            mapOf(Skip.BEHIND_DIALOG to INFO_ROWS + "Çözümü gör" + "Geri" + "Çözümü değiştir" + "Çözümü sil"),
            listOf("Sil", "Vazgeç"),
        )
}
