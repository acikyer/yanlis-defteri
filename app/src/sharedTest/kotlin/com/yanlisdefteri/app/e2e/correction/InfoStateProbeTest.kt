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

private val SUBJECTS = listOf("Fen Bilimleri", "Türkçe", "İnkılap Tarihi", "Din Kültürü", "İngilizce")
private val UNITS = listOf("Çarpanlar ve Katlar", "Üslü İfadeler", "Kareköklü İfadeler")
private val KINDS = listOf("Metin", "Tablo veya grafik", "Günlük hayat")

private val BOOK_PAGE =
    listOf(
        "Geri",
        "Matematik soru bankası, Son kullandığın",
        "Yeni nesil deneme, Matematik",
        "Işık fen soru bankası, Fen Bilimleri",
        "Yeni kitap ekle",
        "Test",
        "Soru no",
        "Tamam",
    )

/** Kaydetme hatası ve bulunamayan soru yeni düğme getirmez; yalnız [InfoAuditTest] ile denetlenir. */
@RunWith(AndroidJUnit4::class)
class InfoStateProbeTest {
    @get:Rule
    val compose = createComposeRule()

    private fun probe(
        screens: InfoScreens,
        skipped: Map<Skip, List<String>>,
        pressed: List<String>,
    ) = assertEquals(pressed.sorted(), compose.pressOnce(screens::open, skipped))

    @Test
    fun rejectedSolution() =
        probe(compose.failedSolution(), otherState(INFO_ROWS + "Geri" + "Çözümü ekle"), listOf("Yeniden dene", "Vazgeç"))

    @Test
    fun failedLoad() = probe(compose.failedLoad(), emptyMap(), listOf("Geri", "Yeniden dene"))

    @Test
    fun lesson() =
        probe(
            compose.lessonPage(),
            mapOf(Skip.SELECTED to listOf("Matematik", "Üçgenler", "Şekil", "Orta")),
            listOf("Geri") + SUBJECTS + UNITS + "6 konunun hepsini göster" + KINDS + "Kolay" + "Zor" + "Tamam",
        )

    // Başka konu seçilir ki açılışta seçili gelen "Üçgenler" de basılsın.
    @Test
    fun lessonWithEveryTopic() {
        val screens =
            InfoScreens(compose) {
                tap("Konu")
                scrollAndTap("6 konunun hepsini göster")
                scrollAndTap("Üslü İfadeler")
            }
        probe(
            screens,
            mapOf(
                Skip.SELECTED to listOf("Matematik", "Üslü İfadeler", "Şekil", "Orta"),
                Skip.OTHER_STATE to
                    listOf("Geri", "Çarpanlar ve Katlar", "Kareköklü İfadeler", "Kolay", "Zor", "Tamam") + SUBJECTS + KINDS,
            ),
            listOf("Veri Analizi", "Basit Olayların Olasılığı", "Üçgenler"),
        )
    }

    @Test
    fun lessonWithoutSubject() =
        probe(
            compose.unchosenLesson(),
            mapOf(Skip.OTHER_STATE to listOf("Geri") + SUBJECTS + KINDS + "Kolay" + "Zor" + "Tamam"),
            listOf("Matematik", "Şekil", "Orta"),
        )

    @Test
    fun book() = probe(compose.bookPage(), emptyMap(), BOOK_PAGE)

    @Test
    fun emptyBookDialog() = probe(compose.newBookDialog(), mapOf(Skip.BEHIND_DIALOG to BOOK_PAGE), listOf("Kitap adı", "Vazgeç"))

    // Yazılan alan zaten odaktadır; yeniden dokunmak bir şey değiştirmez.
    @Test
    fun filledBookDialog() =
        probe(
            compose.newBookDialog("Deneme seti"),
            mapOf(Skip.BEHIND_DIALOG to BOOK_PAGE, Skip.SELECTED to listOf("Kitap adı"), Skip.OTHER_STATE to listOf("Vazgeç")),
            listOf("Ekle"),
        )
}
