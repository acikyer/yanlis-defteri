package com.yanlisdefteri.app.e2e

import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isSelectable
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.yanlisdefteri.app.testing.Covers
import com.yanlisdefteri.core.model.MistakeReason
import com.yanlisdefteri.core.model.Subject
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith

/** İlk iki örnek biri Matematik, biri Fen sorusudur. */
@RunWith(AndroidJUnit4::class)
class BulkTagE2eTest : AppE2eTest() {
    private fun openBulk() {
        launchNotebook()
        click("Sık liste")
        select(app.entries[0])
        select(app.entries[1])
        shown("2 soru seçili")
        click("Etiketle")
        shown("2 soruyu etiketle")
    }

    private fun chip(text: String) = compose.onNode(hasText(text) and isSelectable())

    @Test
    @Covers("TOP-01")
    fun backChangesNoQuestion() {
        val before = allStored()
        openBulk()
        scrollClick("Fen")
        scrollClick("Dikkatsizlik")

        tap("Geri")

        shown("2 soru seçili")
        shown("6 soru")
        assertEquals(before, allStored())
    }

    @Test
    @Covers("TOP-02", "TOP-07")
    fun chosenSubjectRevealsItsTopicsInASheet() {
        openBulk()
        absent("Konu")

        scrollClick("Fen")
        chip("Fen").assertIsSelected()
        scrollClick("Konu")

        shown("Mevsimlerin Oluşumu")
        absent("Üslü İfadeler")
        click("Mevsimlerin Oluşumu")
        waitGone("Kalıtım")
        shown("Mevsimlerin Oluşumu")
    }

    @Test
    @Covers("TOP-03")
    fun bookSheetChoiceShowsOnTheRow() {
        openBulk()

        scrollClick("Kitap")
        waitText("Kitap adı yaz")
        click("Yaprak Test C")

        waitGone("Kitap adı yaz")
        shown("Yaprak Test C")
    }

    @Test
    @Covers("TOP-04")
    fun testSheetChoiceShowsOnTheRow() {
        openBulk()

        scrollClick("Test")
        waitText("Test adı ya da numarası yaz")
        compose.onNode(hasSetTextAction()).performTextInput("Test 9")
        click("Tamam")

        waitGone("Test adı ya da numarası yaz")
        shown("Test 9")
    }

    @Test
    @Covers("TOP-05")
    fun reasonCanBeChosen() {
        openBulk()

        scrollClick("Süre")

        chip("Süre").assertIsSelected()
        compose.onNodeWithText("2 soruya uygula").assertExists()
    }

    @Test
    @Covers("TOP-06", "DEF-08")
    fun applyWritesOnlyTheTouchedFieldOfTheSelectedQuestions() {
        val before = allStored()
        openBulk()
        scrollClick("Süre")

        compose.onNodeWithText("2 soruya uygula").performClick()

        shown("2 soru güncellendi")
        val selected = app.entries.take(2).map { it.id }.toSet()
        val expected = before.mapValues { (id, row) -> if (id in selected) row.copy(mistakeReason = MistakeReason.TIME) else row }
        assertEquals(expected, allStored())
    }

    @Test
    @Covers("TOP-06")
    fun applyWritesEveryTouchedField() {
        val before = allStored()
        openBulk()
        scrollClick("Fen")
        scrollClick("Konu")
        click("Mevsimlerin Oluşumu")
        scrollClick("Kitap")
        click("Yaprak Test C")
        scrollClick("Test")
        compose.onNode(hasSetTextAction()).performTextInput("Test 9")
        click("Tamam")
        waitGone("Test adı ya da numarası yaz")

        click("2 soruya uygula")

        shown("2 soru güncellendi")
        app.entries.take(2).forEach {
            val row = stored(it)
            assertEquals(Subject.SCIENCE, row.subject)
            assertEquals("fen.mevsimlerin-olusumu", row.topicId)
            assertEquals("Yaprak Test C", bookName(row.bookId))
            assertEquals("Test 9", row.testName)
            assertEquals(before.getValue(it.id).mistakeReason, row.mistakeReason)
            assertEquals(before.getValue(it.id).questionNo, row.questionNo)
        }
        app.entries.drop(2).forEach { assertEquals(before.getValue(it.id), stored(it)) }
    }
}
