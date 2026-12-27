package com.yanlisdefteri.app.e2e

import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

private const val STAYS_SELECTED = "Zaten seçili olan seçili kalır"

/** Her ekranda basınca hiçbir şey yapmayan düğme aranır. */
@RunWith(AndroidJUnit4::class)
class DeadButtonE2eTest : AppE2eTest() {
    // Adın virgülden sonrası tarih ve sayıya göre değişir; yalnız ilk parça karşılaştırılır.
    private fun assertPressed(
        pressed: List<String>,
        vararg expected: String,
    ) = assertEquals(
        "Basılmayan düğme; basılan: $pressed",
        emptyList<String>(),
        expected.toList() - pressed.map { it.substringBefore(",") }.toSet(),
    )

    @Test
    fun everyDeclaredRouteIsRegisteredInTheGraph() {
        val registration = Regex("""\b(?:composable|dialog)<(?:[\w.]+\.)?(\w+)>""")
        val declaration = Regex("""\b(?:class|object) (\w+Route)\b""")
        val sources =
            File("src/main/kotlin")
                .walk()
                .filter { it.extension == "kt" }
                .map { it.readText() }
                .toList()

        fun names(pattern: Regex) = sources.flatMap { text -> pattern.findAll(text).map { it.groupValues[1] } }.toSet()
        val declared = names(declaration)

        assertTrue("Rota taraması çalışmıyor: $declared", "HomeRoute" in declared)
        assertEquals("Grafa bağlanmamış rota", emptySet<String>(), declared - names(registration))
    }

    @Test
    fun home() {
        val pressed = pressAll(mapOf("Ana ekran" to STAYS_SELECTED), ::launchHome)

        assertPressed(pressed, "Ayarlar", "Fotoğraf çek", "Galeri", "Defter", "Soru ekle", "Konular", "A4 hazırla")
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

        val allowed =
            mapOf(
                "Defter" to STAYS_SELECTED,
                "Matematik 3" to STAYS_SELECTED,
                "Sık liste" to STAYS_SELECTED,
            )

        val pressed = pressAll(allowed, open)

        assertPressed(
            pressed,
            "Ara",
            "Süz",
            "Öğretmene sor listesi",
            "Etiketle",
            "A4 yap",
            "Süzmeyi temizle",
            "Geniş",
            "Üçgenler",
            "Üslü İfadeler",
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
    fun filter() {
        // "Bu ay" sayısı ayın gününe bağlı kalmasın diye bütün örnekler bugüne yazılır.
        resetData(app.entries.map { it.copy(addedOn = app.today) })

        val pressed = pressAll(mapOf("Bu ay" to STAYS_SELECTED), ::openFilter)

        assertPressed(pressed, "Geri", "Temizle", "3 soruyu göster", "Matematik", "Bu hafta", "Tarih seç", "Süre")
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

        val pressed = pressAll(emptyMap(), open)

        assertPressed(pressed, "Geri", "Defterde ara", "Üçgenler", "Üslü İfadeler", "Basit Olayların Olma Olasılığı")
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

        val pressed = pressAll(emptyMap(), open)

        assertPressed(pressed, "Geri", "1 soruya uygula", "Fen", "Konu", "Kitap", "Test", "Bilgi eksiği", "Süre")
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
        val pressed = pressAll(emptyMap(), open)

        assertPressed(pressed, "Geri", "Geri al", "Soruldu", "Kuvâ-yı Millîye", "1 soruyu PDF yapıp gönder")
    }
}
