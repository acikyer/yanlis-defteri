package com.yanlisdefteri.app.ui.tagging

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.DeviceConfigurationOverride
import androidx.compose.ui.test.FontScale
import androidx.compose.ui.test.ForcedSize
import androidx.compose.ui.test.junit4.ComposeContentTestRule
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.then
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.yanlisdefteri.app.testing.captureScreen
import com.yanlisdefteri.app.ui.components.LocalImageContext
import com.yanlisdefteri.core.model.Subject
import java.time.LocalDate
import kotlinx.coroutines.Dispatchers
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

private val TODAY: LocalDate = LocalDate.of(2026, 12, 26)

private fun ComposeContentTestRule.capture(
    name: String,
    page: TagPage,
    fontScale: Float = 1f,
    info: QuestionInfo = SAMPLE_INFO,
    height: Int = 780,
    adjust: TaggingUiState.() -> TaggingUiState = { this },
) {
    val loaded =
        Loaded(
            info.copy(imagePath = samplePhoto("question"), reviewStatus = ReviewStatus.NextReview(TODAY)),
            listOf(
                BookOption("b1", "Matematik soru bankası", null, lastUsed = true),
                BookOption("b2", "Yeni nesil deneme", null, lastUsed = false, colorIndex = 1),
            ),
            null,
            mapOf(Subject.MATH to MATH_TOPICS),
        )
    val state = uiState(loaded, TaggingDraft(page = page), TODAY).adjust()
    val files =
        captureScreen(name) {
            // Görseller çekimden önce yüklensin diye eşzamanlı çözülür.
            CompositionLocalProvider(LocalImageContext provides Dispatchers.Unconfined) {
                Sized(fontScale, height) { Screen(state) }
            }
        }
    assertTrue(files.all { it.length() > 0 })
}

@Composable
private fun Sized(
    fontScale: Float,
    height: Int,
    content: @Composable () -> Unit,
) {
    DeviceConfigurationOverride(
        DeviceConfigurationOverride.ForcedSize(DpSize(360.dp, height.dp)) then
            DeviceConfigurationOverride.FontScale(fontScale),
        content,
    )
}

@Composable
private fun Screen(state: TaggingUiState) {
    TaggingScreen(state, {}, TaggingExits({}, {}, {}, {}, {}, {}))
}

@RunWith(AndroidJUnit4::class)
class TaggingCaptureTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun captureInfo() = compose.capture("tagging-info", TagPage.INFO)

    @Test
    fun captureInfoLargeFont() = compose.capture("tagging-info-large", TagPage.INFO, fontScale = 1.5f)

    @Test
    fun captureInfoWithSolution() =
        compose.capture("tagging-info-solution", TagPage.INFO, info = SAMPLE_INFO.copy(solutionPath = samplePhoto("s")))

    @Test
    fun captureLesson() = compose.capture("tagging-lesson", TagPage.LESSON)

    @Test
    fun captureLessonLargeFont() = compose.capture("tagging-lesson-large", TagPage.LESSON, fontScale = 1.5f)

    @Test
    fun captureBook() = compose.capture("tagging-book", TagPage.BOOK)

    @Test
    fun captureBookLargeFont() = compose.capture("tagging-book-large", TagPage.BOOK, fontScale = 1.5f)
}

/** Uzun çekim, kaydırınca görünen alt düğmeleri de gösterir. */
@RunWith(AndroidJUnit4::class)
class TaggingBottomCaptureTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun captureInfoBottom() = compose.capture("tagging-info-bottom", TagPage.INFO, height = 1200)

    @Test
    fun captureInfoBottomLargeFont() = compose.capture("tagging-info-bottom-large", TagPage.INFO, fontScale = 1.5f, height = 1700)

    @Test
    fun captureInfoBottomWithSolution() =
        compose.capture(
            "tagging-info-bottom-solution-large",
            TagPage.INFO,
            fontScale = 1.5f,
            info = SAMPLE_INFO.copy(solutionPath = samplePhoto("s")),
            height = 1700,
        )

    @Test
    fun captureSolutionFailureLargeFont() =
        compose.capture("tagging-info-failed-large", TagPage.INFO, fontScale = 1.5f) {
            copy(solutionError = TaggingError.GALLERY)
        }
}
