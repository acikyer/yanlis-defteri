package com.yanlisdefteri.app.ui.notebook

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasAnyDescendant
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.yanlisdefteri.core.curriculum.Curriculum
import com.yanlisdefteri.core.curriculum.CurriculumUnit
import com.yanlisdefteri.core.curriculum.SubjectCurriculum
import com.yanlisdefteri.core.curriculum.Topic
import com.yanlisdefteri.core.model.MistakeReason
import com.yanlisdefteri.core.model.Subject
import com.yanlisdefteri.core.notebook.EntryFilter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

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
        compose.onNodeWithText("Olasılık").performClick()
        compose.onNodeWithContentDescription("Olasılık seç").assertIsOff().performClick()

        assertEquals(listOf("search", "filter", "teacher", "subject MATH", "subject null", "open 1", "toggle 1"), events)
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
        compose.show { NotebookScreen(readyState(selection = listOf("3", "2")), actions) }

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
        val filter = EntryFilter(subject = Subject.MATH, reasons = setOf(MistakeReason.CALCULATION))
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

        state = readyState(filter = EntryFilter(subject = Subject.ENGLISH))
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
        val state = readyState(filter = EntryFilter(subject = Subject.MATH), selection = listOf("1", "2"))
        compose.capture("notebook-selection") { NotebookScreen(state, actions) }
    }

    @Test
    fun smallScreenWithLargeText() {
        val state = readyState(selection = listOf("1", "2", "3")).copy(updatedCount = 3)
        compose.capture("notebook-small") { SmallLargeText { NotebookScreen(state, actions) } }
    }

    @Test
    fun emptyScreen() = compose.capture("notebook-empty") { NotebookScreen(readyState(emptyList()), actions) }

    @Test
    fun compactList() {
        val all = drawnSamples() + com.yanlisdefteri.app.testing.question("9", "Kayıp görsel")
        compose.show { NotebookScreen(readyState(all), actions) }
        click("Sık liste")
        compose.onNodeWithContentDescription("Görsel açılamadı").assertIsDisplayed()
    }

    @Test
    fun longImageIsCutWithHint() {
        compose.show { NotebookScreen(readyState(drawnSamples().filter { it.id == "2" }), actions) }

        compose.onNodeWithText("Devamı", useUnmergedTree = true).assertIsDisplayed()
    }

    @Test
    fun selectedTopicWithoutQuestionsStaysInTheSummary() {
        val state = readyState(filter = EntryFilter(topicIds = setOf("uslu")))
        val unit = CurriculumUnit("u", "u", listOf(Topic("uslu", "Üslü İfadeler")))
        val curriculum = Curriculum(1, listOf(SubjectCurriculum(Subject.MATH, listOf(unit))))
        compose.show { NotebookScreen(state.copy(curriculum = curriculum), actions) }

        compose.onNodeWithText("Üslü İfadeler").assertIsDisplayed()
    }

    @Test
    fun clearFilterSharesTheSummaryRow() {
        compose.show { NotebookScreen(readyState(filter = EntryFilter(subject = Subject.MATH)), actions) }

        val summary = compose.onNodeWithText("Matematik").getUnclippedBoundsInRoot()
        val clear = compose.onNodeWithText("Süzmeyi temizle").assertHeightIsAtLeast(48.dp).getUnclippedBoundsInRoot()

        assertTrue(summary.top < clear.bottom && clear.top < summary.bottom)
        assertTrue(clear.left >= summary.right)
    }

    @Test
    fun selectionBarFitsOneRow() {
        val state = readyState(selection = listOf("1", "2", "3"))
        compose.show { Box(Modifier.size(360.dp, 640.dp)) { NotebookScreen(state, actions) } }

        val close = compose.onNodeWithContentDescription("Kapat").getUnclippedBoundsInRoot()
        val count = compose.onNodeWithText("3 soru seçili").getUnclippedBoundsInRoot()
        val make = compose.onNodeWithText("A4 yap").getUnclippedBoundsInRoot()

        assertTrue(close.left < count.left && count.right < make.left)
        assertTrue(make.top < close.bottom && close.top < make.bottom)
    }

    @Test
    fun selectionBarLabelsStayOnOneLineAt360() = assertSelectionLabelsOnOneLine("selection-360", 360.dp, 1.15f, 3)

    @Test
    fun selectionBarLabelsStayOnOneLineAt390() = assertSelectionLabelsOnOneLine("selection-390", 390.dp, 1.3f, 12)

    private fun assertSelectionLabelsOnOneLine(
        name: String,
        width: Dp,
        fontScale: Float,
        selected: Int,
    ) {
        val state = readyState(selection = (1..selected).map { "$it" })
        compose.capture(name) {
            val density = LocalDensity.current.density
            CompositionLocalProvider(LocalDensity provides Density(density, fontScale)) {
                Box(Modifier.requiredSize(width, 640.dp)) { NotebookScreen(state, actions) }
            }
        }

        listOf("A4 yap", "Etiketle").forEach { label ->
            val layouts = mutableListOf<TextLayoutResult>()
            compose
                .onNodeWithText(label, useUnmergedTree = true)
                .performSemanticsAction(SemanticsActions.GetTextLayoutResult) { it(layouts) }
            assertEquals(label, 1, layouts.single().lineCount)
        }
    }

    @Test
    fun selectAllIsDisabledWhenEverythingShownIsSelected() {
        compose.show { NotebookScreen(readyState(selection = listOf("1", "2", "3", "4")), actions) }

        compose.onNodeWithText("Tümünü seç").assertIsNotEnabled()
    }

    @Test
    fun summaryAndViewSwitchScrollAwayWithTheList() {
        compose.show { NotebookScreen(readyState(filter = EntryFilter(subject = Subject.MATH)), actions) }

        compose.onNode(hasScrollToIndexAction() and hasAnyDescendant(hasText("Sık liste"))).performScrollToIndex(2)

        compose.onNodeWithText("Süzmeyi temizle").assertDoesNotExist()
        compose.onNodeWithText("Sık liste").assertDoesNotExist()
        compose.onNodeWithText("Matematik 2").assertIsDisplayed()
    }

    @Test
    fun thumbnailShowsTheWholeWidthOfTheImage() {
        val path = stripedImage()
        compose.show { Thumbnail(path, Modifier.testTag("thumb")) }

        val pixels = compose.onNodeWithTag("thumb").captureToImage().toPixelMap()

        val right = pixels[pixels.width * 19 / 20, pixels.height / 8]
        assertTrue(right.red > 0.8f && right.green < 0.2f)
    }

    private fun stripedImage(): String {
        val bitmap = Bitmap.createBitmap(720, 400, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        canvas.drawColor(android.graphics.Color.WHITE)
        val red = Paint().apply { color = android.graphics.Color.RED }
        canvas.drawRect(600f, 0f, 720f, 400f, red)
        val file = File(InstrumentationRegistry.getInstrumentation().targetContext.cacheDir, "serit.png")
        file.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
        return file.absolutePath
    }
}
