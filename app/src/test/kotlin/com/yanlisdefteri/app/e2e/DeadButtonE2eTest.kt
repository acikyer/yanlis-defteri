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
        probe(mapOf("Ana ekran" to STAYS_SELECTED), ::launchHome)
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
            mapOf(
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
    fun filter() {
        // "Bu ay" sayısı ayın gününe bağlı kalmasın diye bütün örnekler bugüne yazılır.
        resetData(app.entries.map { it.copy(addedOn = app.today) })

        probe(mapOf("Bu ay" to STAYS_SELECTED), ::openFilter)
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

        probe(emptyMap(), open)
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
        probe(emptyMap(), open)
    }
}
