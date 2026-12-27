@file:Suppress("InvalidPackageDeclaration", "ktlint:standard:package-name")

package com.yanlisdefteri.app.flow.correction

import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isEnabled
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.yanlisdefteri.app.R
import com.yanlisdefteri.app.flow.see
import com.yanlisdefteri.app.flow.tap
import com.yanlisdefteri.app.flow.tapDescription
import com.yanlisdefteri.app.flow.waitFor
import com.yanlisdefteri.app.flow.waitUntil
import com.yanlisdefteri.app.testing.Covers
import com.yanlisdefteri.app.testing.samples.SamplePage
import com.yanlisdefteri.data.db.DuplicateDecision
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Aynı soru uyarısının Sonuçlar dışındaki halleri: kayıtlı soru ve henüz kaydedilmemiş eş. */
@Suppress("TooManyFunctions") // Her test bir akıştır; adımlar yanında durur.
@RunWith(AndroidJUnit4::class)
class SavedDuplicateFlowTest {
    @get:Rule
    val compose = createEmptyComposeRule()

    private val flow by lazy { CorrectionFlow(compose) }
    private val robot get() = flow.robot

    @Before
    fun setUp() = flow.setUp()

    @After
    fun tearDown() = flow.tearDown()

    private fun draftOf(page: SamplePage): String {
        val known = flow.drafts().map { it.id }.toSet()
        flow.seed(flow.sample(page))
        return flow.drafts().single { it.id !in known }.id
    }

    private fun save(id: String) = runBlocking { flow.data.questions.save(listOf(id)) }

    /** İnternetsiz kayıt: eş işareti konmuş soru karar sorulmadan deftere girmiştir. */
    private fun twoSavedCopies(): Pair<String, String> {
        val first = draftOf(SamplePage.CLEAN)
        save(first)
        val second = draftOf(SamplePage.DUPLICATE)
        assertEquals(first, robot.question(second).duplicateOfId)
        save(second)
        return first to second
    }

    /** Defterde en yeni soru en üsttedir. */
    private fun openNewestQuestion() {
        flow.openHome()
        robot.tap("Defter")
        robot.waitFor(hasText(NO_TOPIC) and hasClickAction())
        compose.onAllNodesWithText(NO_TOPIC).onFirst().performClick()
        robot.see("Soru bilgisi")
    }

    private fun openWarning() {
        robot.tap(LINE)
        robot.see("Bu soru defterde var")
        robot.waitFor(hasText("Yenisini ekleme") and isEnabled())
    }

    private fun askToDrop() {
        robot.tap("Yenisini ekleme")
        robot.see(ASK)
        robot.see("Çözümü ve tekrar geçmişi de silinir.")
    }

    @Test
    @Covers("AYN-06")
    fun cancellingTheConfirmationKeepsBothSavedCopies() {
        val (first, second) = twoSavedCopies()
        openNewestQuestion()
        openWarning()
        askToDrop()
        assertEquals(2, flow.saved().size)

        checkNotNull(flow.scenario).recreate()
        robot.see(ASK)
        robot.tap("Vazgeç")

        compose.waitForIdle()
        compose.onNodeWithText(ASK).assertDoesNotExist()
        compose.onNodeWithText("Bu soru defterde var").assertExists()
        assertEquals(setOf(first, second), flow.saved().map { it.id }.toSet())
        assertNull(robot.question(second).duplicateDecision)
    }

    @Test
    @Covers("AYN-05", "SOR-25")
    fun droppingTheSavedCopyDeletesItAndReturnsToTheNotebook() {
        val (first, second) = twoSavedCopies()
        openNewestQuestion()
        openWarning()
        askToDrop()

        robot.tap("Sil")

        // Defterdeki sayaç, silme tamamlanınca güncellenir.
        robot.see("1 soru")
        assertEquals(listOf(first), flow.saved().map { it.id })
        compose.waitForIdle()
        compose.onNodeWithText("Soru bilgisi").assertDoesNotExist()
        compose.onNodeWithText(robot.application.getString(R.string.tagging_missing_title)).assertDoesNotExist()
        assertTrue(flow.saved().none { it.id == second })
        // Sekme değişip geri gelince silinen sorunun ekranı açılmaz.
        robot.tap("Ana ekran")
        robot.tap("Defter")
        compose.onNodeWithText("Soru bilgisi").assertDoesNotExist()
    }

    @Test
    @Covers("AYN-01", "AYN-03")
    fun keepingBothReturnsToTheInfoScreenWithoutTheLine() {
        val (_, second) = twoSavedCopies()
        openNewestQuestion()
        openWarning()

        robot.tapDescription("Geri")
        robot.see(LINE)
        assertNull(robot.question(second).duplicateDecision)

        openWarning()
        robot.tap("Farklı soru, ikisi de kalsın")

        robot.see("Soru bilgisi")
        robot.waitUntil { compose.onAllNodesWithText(LINE).fetchSemanticsNodes().isEmpty() }
        assertEquals(DuplicateDecision.KEEP_BOTH, robot.question(second).duplicateDecision)
        assertEquals(2, flow.saved().size)

        openNewestQuestion()
        compose.onNodeWithText(LINE).assertDoesNotExist()
    }

    @Test
    fun deletingTheTwinClearsTheLine() {
        val (first, second) = twoSavedCopies()
        openNewestQuestion()
        robot.see(LINE)

        runBlocking { flow.data.questions.delete(listOf(first)) }

        robot.waitUntil { compose.onAllNodesWithText(LINE).fetchSemanticsNodes().isEmpty() }
        assertNull(robot.question(second).duplicateOfId)
    }

    @Test
    fun twoUnsavedCopiesAreNotCalledNotebookQuestions() {
        val first = draftOf(SamplePage.CLEAN)
        val second = draftOf(SamplePage.DUPLICATE)
        // İşlem hattı bu işareti koyacak; ekran şimdiden hazır.
        runBlocking { flow.data.questions.markDuplicate(second, first) }
        flow.openResults()

        robot.tap("2 soruyu deftere kaydet")
        robot.see("1 soru iki kez eklendi, yine de eklensin mi?")
        robot.tap("Vazgeç")
        robot.tap(hasText("1 soru iki kez eklendi"))
        robot.see("Bu soru iki kez eklendi")
        robot.see("Önceki fotoğraf")
        compose.onNodeWithText("Defterdeki soru henüz hiç tekrar edilmedi.").assertDoesNotExist()
        compose.onNodeWithText("Defterdeki").assertDoesNotExist()
        robot.tapDescription("Geri")
        robot.see("1 soru iki kez eklendi")

        runBlocking { flow.data.questions.delete(listOf(first)) }

        robot.see("1 soru hazır")
        robot.waitUntil { compose.onAllNodesWithText("1 soru iki kez eklendi").fetchSemanticsNodes().isEmpty() }
        assertNull(robot.question(second).duplicateOfId)
    }

    private companion object {
        const val ASK = "Bu soru silinsin mi?"
        const val LINE = "Bu soru defterde zaten var"
        const val NO_TOPIC = "Konusuz soru"
    }
}
