package com.yanlisdefteri.app.ui.notebook

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.yanlisdefteri.core.model.Subject
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
@Suppress("TooManyFunctions")
class NotebookScreenTest {
    @get:Rule
    val compose = createComposeRule()

    private val events = mutableListOf<String>()

    private val actions =
        NotebookActions(
            onSearch = { events.add("search") },
            onFilter = { events.add("filter") },
            onTeacherList = { events.add("teacher") },
            onSelectSubject = { events.add("subject ${it.subject}") },
            onOpenQuestion = { events.add("open $it") },
            onToggle = { events.add("toggle $it") },
            onSelectAll = { events.add("all") },
            onClearSelection = { events.add("none") },
            onTag = { events.add("tag") },
            onMakeA4 = { events.add("a4 $it") },
            onRetry = { events.add("retry") },
            onDismissNotice = { events.add("dismiss") },
        )

    private fun click(text: String) = compose.onNodeWithText(text).performClick()

    private fun tap(description: String) = compose.onNodeWithContentDescription(description).performClick()


    @Test
    fun headerChipsAndCardsReportEvents() {
        compose.show { NotebookScreen(readyState(), actions) }

        compose.onNodeWithText("4 soru").assertIsDisplayed()
        compose.onNodeWithText("Tümü").assertIsSelected()
        tap("Ara")
        tap("Süz")
        tap("Öğretmene sor listesi")
        click("Matematik 2")
        click("Tümü")
        compose.onNodeWithText("Üçgenler").performClick()
        compose.onNodeWithContentDescription("Üçgenler seç").assertIsOff().performClick()

        assertEquals(listOf("search", "filter", "teacher", "subject MATH", "subject null", "open 2", "toggle 2"), events)
    }

    @Test
    fun compactViewShowsReviewStatesAndKeepsActions() {
        compose.show { NotebookScreen(readyState(), actions) }

        click("Sık liste")

        compose.onNodeWithText("Sık liste").assertIsSelected()
        compose.onNodeWithText("Yarın tekrar").assertIsDisplayed()
        compose.onNodeWithText("Bugün tekrar").assertIsDisplayed()
        compose.onNodeWithText("3 gün sonra tekrar").assertIsDisplayed()
        compose.onNodeWithText("Öğrenildi").assertIsDisplayed()
        click("Basınç")
        tap("Basınç seç")
        assertEquals(listOf("open 3", "toggle 3"), events)
    }

    @Test
    fun selectionBarReportsEveryAction() {
        compose.show { NotebookScreen(readyState(selection = listOf(3L, 2L)), actions) }

        compose.onNodeWithText("2 soru seçili").assertIsDisplayed()
        compose.onNodeWithContentDescription("Üçgenler seç").assertIsOn()
        click("Tümünü seç")
        click("Etiketle")
        click("A4 yap")
        tap("Kapat")

        assertEquals(listOf("all", "tag", "a4 [3, 2]", "none"), events)
    }

    @Test
    fun activeFilterShowsSummaryCountsAndClearButton() {
        val filter = NotebookFilter(subject = Subject.MATH, reasons = setOf(MistakeReason.CALCULATION))
        compose.show { NotebookScreen(readyState(filter = filter), actions) }

        compose.onNodeWithText("1 soru gösteriliyor, toplam 4").assertIsDisplayed()
        compose.onNodeWithText("Matematik · İşlem hatası").assertIsDisplayed()
        click("Süzmeyi temizle")

        assertEquals(listOf("subject null"), events)
    }

    @Test
    fun emptyResultEmptyNotebookLoadingAndErrorAreDifferent() {
        var state by mutableStateOf<NotebookUiState>(NotebookUiState.Loading)
        compose.show { NotebookScreen(state, actions) }
        compose.onNodeWithContentDescription("Yükleniyor").assertIsDisplayed()
        compose.onNodeWithText("Defterin boş").assertDoesNotExist()
        compose.onNodeWithContentDescription("Ara").assertIsNotEnabled()

        state = NotebookUiState.Failed
        compose.onNodeWithText("Sorular açılamadı").assertIsDisplayed()
        click("Tekrar dene")

        state = readyState(emptyList())
        compose.onNodeWithText("Defterin boş").assertIsDisplayed()

        state = readyState(filter = NotebookFilter(subject = Subject.ENGLISH))
        compose.onNodeWithText("Süzgece uyan soru yok").assertIsDisplayed()
        compose.onNodeWithContentDescription("Süz").assertIsEnabled()
        click("Süzmeyi temizle")

        assertEquals(listOf("retry", "subject null"), events)
    }

    @Test
    fun updatedNoticeIsShownAndDismissesItself() {
        compose.mainClock.autoAdvance = false
        compose.show { NotebookScreen(readyState().copy(updatedCount = 3), actions) }
        compose.mainClock.advanceTimeByFrame()
        compose.onNodeWithText("3 soru güncellendi").assertIsDisplayed()

        compose.mainClock.advanceTimeBy(60_000)

        assertEquals(listOf("dismiss"), events)
    }

    @Test
    fun wideList() = compose.capture("notebook-wide") { NotebookScreen(readyState(), actions) }

    @Test
    fun selectionAndFilter() {
        val state = readyState(filter = NotebookFilter(subject = Subject.MATH), selection = listOf(1L, 2L))
        compose.capture("notebook-selection") { NotebookScreen(state, actions) }
    }

    @Test
    fun smallScreenWithLargeText() {
        val state = readyState(selection = listOf(1L, 2L, 3L)).copy(updatedCount = 3)
        compose.capture("notebook-small") { SmallLargeText { NotebookScreen(state, actions) } }
    }

    @Test
    fun emptyScreen() = compose.capture("notebook-empty") { NotebookScreen(readyState(emptyList()), actions) }

    @Test
    fun compactList() {
        val all = drawnSamples() + com.yanlisdefteri.app.testing.question(9, "Kayıp görsel")
        compose.show { NotebookScreen(readyState(all), actions) }
        click("Sık liste")
        compose.onNodeWithContentDescription("Görsel açılamadı").assertIsDisplayed()
    }

    @Test
    fun longImageIsCutWithHint() {
        compose.show { NotebookScreen(readyState(drawnSamples().filter { it.id == 2L }), actions) }

        compose.onNodeWithText("Devamı", useUnmergedTree = true).assertIsDisplayed()
    }
}
