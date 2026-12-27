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

private const val NOT_BUILT = "Hedef ekran uygulamada henüz yok; basınca uygulama kapanır"
private const val STAYS_SELECTED = "Zaten seçili olan seçili kalır"
private const val QUESTION_ROUTE = "QuestionInfoRoute"
private const val PHOTO = "Fotoğraf çek"
private const val GALLERY = "Galeri"
private const val ADD = "Soru ekle"

/** Düğmenin açacağı rota; muafiyet yalnız o rota kayıtlı değilken geçerlidir. */
private val missingTargets = mapOf(PHOTO to "CameraRoute", GALLERY to "GalleryRoute", ADD to "GalleryRoute")

private fun exempt(vararg labels: String) =
    labels.associateWith {
        check(it in missingTargets) { "Muafiyetin rotası yazılmamış: $it" }
        NOT_BUILT
    }

/** Her ekranda basınca hiçbir şey yapmayan düğme aranır. */
@RunWith(AndroidJUnit4::class)
class DeadButtonE2eTest : AppE2eTest() {
    @Test
    fun exemptedRoutesAreStillMissingFromTheGraph() {
        val registration = Regex("""\b(?:composable|dialog)<(?:[\w.]+\.)?(\w+)>""")
        val registered =
            File("src/main/kotlin")
                .walk()
                .filter { it.extension == "kt" }
                .flatMap { registration.findAll(it.readText()) }
                .map { it.groupValues[1] }
                .toSet()

        assertTrue("Rota taraması çalışmıyor: $registered", "HomeRoute" in registered)
        assertEquals(
            "Kayıtlı rotanın muafiyeti silinmeli",
            emptySet<String>(),
            (missingTargets.values + QUESTION_ROUTE).toSet() intersect registered,
        )
    }

    private fun questionRows(open: () -> Unit): Map<String, String> {
        open()
        val names = compose.clickableNamesStartingWith(app.entries.map(::name).toSet())
        return names.associateWith { NOT_BUILT }
    }

    @Test
    fun home() {
        probe(exempt(PHOTO, GALLERY, ADD) + ("Ana ekran" to STAYS_SELECTED), ::launchHome)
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
            questionRows(open) + exempt(ADD) +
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
