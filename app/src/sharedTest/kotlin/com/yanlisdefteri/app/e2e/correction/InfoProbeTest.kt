package com.yanlisdefteri.app.e2e.correction

import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.yanlisdefteri.app.testing.ui.DeadButtonProbe
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

private const val BEHIND = "Pencerenin arkasında kalır, dokunulamaz; pencere kapalıyken ayrıca taranır"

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

@RunWith(AndroidJUnit4::class)
class InfoProbeTest {
    @get:Rule
    val compose = createComposeRule()

    private fun probe(
        screens: InfoScreens,
        behind: List<String> = emptyList(),
    ) {
        DeadButtonProbe(compose, open = screens::open, allowed = behind.associateWith { BEHIND }).probe()
    }

    @Test
    fun info() = probe(compose.plainInfo())

    @Test
    fun infoWithSolution() = probe(compose.solvedInfo())

    @Test
    fun deleteConfirmation() = probe(compose.deleteDialog(), INFO_ROWS + "Geri" + "Çözümü ekle")

    // Kaydedilmemiş neden seçiliyken açılır; satırlar aynıdır.
    @Test
    fun discardConfirmation() = probe(compose.discardDialog(), INFO_ROWS + "Geri" + "Çözümü ekle")

    @Test
    fun solutionSourceDialog() = probe(compose.sourceDialog(), INFO_ROWS + "Geri" + "Çözümü ekle")

    // Görüntüleyicinin "Geri" düğmesi taransın diye arkadaki aynı adlı düğme listede değildir.
    @Test
    fun solutionViewer() = probe(compose.solutionViewer(), INFO_ROWS + "Çözümü gör")

    @Test
    fun removeSolutionConfirmation() =
        probe(compose.removeSolutionDialog(), INFO_ROWS + "Çözümü gör" + "Geri" + "Çözümü sil")
}
