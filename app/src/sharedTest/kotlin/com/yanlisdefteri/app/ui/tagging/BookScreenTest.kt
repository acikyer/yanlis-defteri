package com.yanlisdefteri.app.ui.tagging

import com.yanlisdefteri.app.testing.Covers
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class BookScreenTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private fun openPage(
        row: String,
        gateway: FakeTaggingGateway = FakeTaggingGateway(),
    ): TaggingTestHost {
        val host = TaggingTestHost(compose, gateway).open()
        host.scrollAndTap(row)
        return host
    }

    private fun field(label: String) = compose.onNode(hasSetTextAction() and hasText(label))

    @Test
    @Covers("KIT-01")
    fun kit01BackDiscardsBookAndTest() {
        val host = openPage("Kitap")
        host.scrollAndTap("Yeni nesil deneme")
        field("Test").performScrollTo().performTextReplacement("99")

        compose.onNodeWithContentDescription("Geri").performClick()

        compose.onNodeWithText("Matematik soru bankası").assertExists()
        compose.onNodeWithText("62").assertExists()
    }

    @Test
    @Covers("KIT-02")
    fun kit02SecondTapOnSelectedBookClearsIt() {
        val host = openPage("Kitap")
        compose.onNodeWithText("Matematik soru bankası").assertIsSelected()

        host.scrollAndTap("Matematik soru bankası")
        compose.onNodeWithText("Matematik soru bankası").assertIsNotSelected()
        host.scrollAndTap("Yeni nesil deneme")

        compose.onNodeWithText("Yeni nesil deneme").assertIsSelected()
    }

    @Test
    @Covers("KIT-03", "KIT-08")
    fun kit03NewBookIsAddedAndSelected() {
        val host = openPage("Kitap")

        host.scrollAndTap("Yeni kitap ekle")
        compose.onNodeWithText("Ekle").assertIsNotEnabled()
        field("Kitap adı").performTextInput("  IŞIK FEN SORU BANKASI ")
        compose.onNodeWithText("Bu adda bir kitap var.").assertIsDisplayed()
        compose.onNodeWithText("Ekle").assertIsNotEnabled()
        field("Kitap adı").performTextReplacement("Deneme seti")
        host.tap("Ekle")

        compose.onNodeWithText("Deneme seti").performScrollTo().assertIsSelected()
        compose.onNodeWithText("Kitap adı").assertDoesNotExist()
    }

    @Test
    fun kit03FailedAddKeepsDialogAndName() {
        val host = openPage("Kitap")
        host.gateway.writeFails = true

        host.scrollAndTap("Yeni kitap ekle")
        field("Kitap adı").performTextInput("Deneme seti")
        host.tap("Ekle")

        compose.onNodeWithText("Kitap eklenemedi. Yeniden dene.").assertIsDisplayed()
        field("Kitap adı").assertTextContains("Deneme seti")
    }

    @Test
    @Covers("KIT-06")
    fun kit04To06TypedValuesAppearOnInfoPage() {
        val host = openPage("Test")

        field("Test").performScrollTo().performTextReplacement("12A")
        field("Soru no").performScrollTo().performTextReplacement("15")
        field("Test").assertTextContains("12A")
        host.tap("Tamam")

        compose.onNodeWithText("12A").assertExists()
        compose.onNodeWithText("15").assertExists()
        host.tap("Kaydet")
        assertEquals("12A", host.gateway.saved.single().first.test)
    }

    @Test
    fun kit05QuestionNumberTakesAtMostFourDigits() {
        openPage("Soru no")

        field("Soru no").performScrollTo().performTextReplacement("a12-3456")

        field("Soru no").assertTextContains("1234")
    }

    @Test
    @Covers("KIT-06")
    fun kit06BookAndTestMayStayEmpty() {
        val host = openPage("Kitap")

        host.scrollAndTap("Matematik soru bankası")
        field("Test").performScrollTo().performTextReplacement("")
        field("Soru no").performScrollTo().performTextReplacement("")
        host.tap("Tamam")
        host.tap("Kaydet")

        val saved = host.gateway.saved.single().first
        assertEquals(Triple(null, "", ""), Triple(saved.bookId, saved.test, saved.questionNumber))
    }

    @Test
    fun kit06NewQuestionStartsWithLastBookAndTest() {
        val info = QuestionInfo(isNew = true)
        openPage("Kitap", FakeTaggingGateway(info))

        compose.onNodeWithText("Yeni nesil deneme").assertIsSelected()
        field("Test").assertTextContains("14")
    }
}
