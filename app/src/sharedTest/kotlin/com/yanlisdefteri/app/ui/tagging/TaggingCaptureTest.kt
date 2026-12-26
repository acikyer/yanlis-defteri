package com.yanlisdefteri.app.ui.tagging

import androidx.compose.runtime.Composable
import androidx.compose.ui.test.DeviceConfigurationOverride
import androidx.compose.ui.test.FontScale
import androidx.compose.ui.test.ForcedSize
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.then
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.yanlisdefteri.app.testing.captureScreen
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate

private val TODAY: LocalDate = LocalDate.of(2026, 12, 26)

@RunWith(AndroidJUnit4::class)
class TaggingCaptureTest {
    @get:Rule
    val compose = createComposeRule()

    private val gateway = FakeTaggingGateway()

    private fun capture(
        name: String,
        page: TagPage,
        fontScale: Float = 1f,
        info: QuestionInfo = SAMPLE_INFO,
    ) {
        val loaded =
            Loaded(
                info.copy(imagePath = samplePhoto("question"), reviewStatus = ReviewStatus.NextReview(TODAY)),
                listOf(
                    BookOption(1, "Matematik soru bankası", null, lastUsed = true),
                    BookOption(2, "Yeni nesil deneme", null, lastUsed = false),
                ),
                null,
            )
        val state = gateway.uiState(loaded, TaggingDraft(page = page), TODAY)
        val files = compose.captureScreen(name) { Sized(fontScale) { Screen(state) } }
        assertTrue(files.all { it.length() > 0 })
    }

    @Composable
    private fun Sized(
        fontScale: Float,
        content: @Composable () -> Unit,
    ) {
        DeviceConfigurationOverride(
            DeviceConfigurationOverride.ForcedSize(DpSize(360.dp, 780.dp)) then
                DeviceConfigurationOverride.FontScale(fontScale),
            content,
        )
    }

    @Composable
    private fun Screen(state: TaggingUiState) {
        TaggingScreen(state, {}, TaggingExits({}, {}, {}, {}))
    }

    @Test
    fun captureInfo() = capture("tagging-info", TagPage.INFO)

    @Test
    fun captureInfoLargeFont() = capture("tagging-info-large", TagPage.INFO, fontScale = 1.5f)

    @Test
    fun captureInfoWithSolution() =
        capture("tagging-info-solution", TagPage.INFO, info = SAMPLE_INFO.copy(solutionPath = samplePhoto("s")))

    @Test
    fun captureLesson() = capture("tagging-lesson", TagPage.LESSON)

    @Test
    fun captureLessonLargeFont() = capture("tagging-lesson-large", TagPage.LESSON, fontScale = 1.5f)

    @Test
    fun captureBook() = capture("tagging-book", TagPage.BOOK)

    @Test
    fun captureBookLargeFont() = capture("tagging-book-large", TagPage.BOOK, fontScale = 1.5f)
}
