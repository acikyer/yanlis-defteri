package com.yanlisdefteri.app.ui.topics

import androidx.compose.runtime.Composable
import androidx.compose.ui.test.assertHasNoClickAction
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.yanlisdefteri.app.testing.captureScreen
import com.yanlisdefteri.app.ui.theme.YanlisDefteriTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class TopicBooksTabTest {
    @get:Rule
    val compose = createComposeRule()

    private val events = mutableListOf<String>()

    @Composable
    private fun Screen(state: TopicsUiState = content()) {
        TopicsScreen(
            state = state,
            onOpenTopic = { events += "topic:$it" },
            onOpenBook = { book, test -> events += "book:$book:$test" },
            onOpenRanking = { events += "ranking" },
            onRetry = { events += "retry" },
        )
    }

    private fun show(state: TopicsUiState = content()) = compose.setContent { YanlisDefteriTheme { Screen(state) } }

    @Test
    fun booksReportBookAndTestClicks() {
        val files = compose.captureScreen("topics-books", { compose.onNodeWithText("Kitaplar").performClick() }) { Screen() }

        assertTrue(files.all { it.length() > 0 })
        compose.onNodeWithContentDescription("Liste olarak gör").assertDoesNotExist()
        compose.onNodeWithText("Matematik soru bankası").performClick()
        compose.onNodeWithText("Test 62").assertHeightIsAtLeast(48.dp).performClick()
        compose.onNodeWithText("Test yazılmamış").assertHasNoClickAction()

        assertEquals(listOf("book:Matematik soru bankası:null", "book:Matematik soru bankası:62"), events)
    }

    @Test
    fun longTestListExpandsAndStaysExpandedAfterRestore() {
        val records = (1..7).map { entry(book = "K", test = "$it") }
        val restoration = StateRestorationTester(compose)
        restoration.setContent { YanlisDefteriTheme { Screen(content(records)) } }
        compose.onNodeWithText("Kitaplar").performClick()

        compose.onNodeWithText("Test 5").assertExists()
        compose.onNodeWithText("Test 6").assertDoesNotExist()
        compose.onNodeWithText("7 testin hepsini göster").performScrollTo().performClick()
        restoration.emulateSavedInstanceStateRestore()

        compose.onNodeWithText("Test 7").assertExists()
        compose.onNodeWithText("7 testin hepsini göster").assertDoesNotExist()
    }

    @Test
    fun digitTestNameThatWouldRepeatALabelStaysAsDigits() {
        show(content(listOf(entry(book = "K", test = "62"), entry(book = "K", test = "Test 62"))))
        compose.onNodeWithText("Kitaplar").performClick()

        compose.onNodeWithText("62").performClick()
        compose.onNodeWithText("Test 62").performClick()

        assertEquals(listOf("book:K:62", "book:K:Test 62"), events)
    }

    @Test
    fun fiveTestsNeedNoExpandButton() {
        show(content((1..5).map { entry(book = "K", test = "$it") }))
        compose.onNodeWithText("Kitaplar").performClick()

        compose.onNodeWithText("Test 5").assertExists()
        compose.onNodeWithText("5 testin hepsini göster").assertDoesNotExist()
    }

    @Test
    fun booksEmptyState() {
        show(content(emptyList()))
        compose.onNodeWithText("Kitaplar").performClick()

        compose.onNodeWithText("Henüz kitap yok").assertIsDisplayed()
    }
}
