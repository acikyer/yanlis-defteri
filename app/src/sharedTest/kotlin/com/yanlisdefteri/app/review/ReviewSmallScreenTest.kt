package com.yanlisdefteri.app.review

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.yanlisdefteri.app.testing.awaiting
import com.yanlisdefteri.app.testing.captureScreen
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalTime

@RunWith(AndroidJUnit4::class)
class ReviewSmallScreenTest {
    @get:Rule
    val compose = createComposeRule()

    @Composable
    private fun SmallLargeText(content: @Composable () -> Unit) {
        val density = LocalDensity.current.density
        CompositionLocalProvider(LocalDensity provides Density(density, fontScale = 1.5f)) {
            Box(Modifier.requiredSize(360.dp, 640.dp)) { content() }
        }
    }

    @Test
    fun cardButtonsStayVisible() {
        val card = reviewCard("1", "Olasılık", withSolution = true, lastResult = LastResult(false, TEST_DAY.minusDays(2)))
        val state = ReviewUiState.Card(card, 4, 10, TEST_DAY, saveFailed = true)
        val actions = ReviewActions({}, { _, _ -> }, {}, {}, {})

        compose.captureScreen(
            "review-card-small",
            prepare =
                compose.awaiting {
                    compose.onAllNodes(hasContentDescription("Soru görseli")).fetchSemanticsNodes().isNotEmpty()
                },
        ) { SmallLargeText { CardReviewScreen(state, actions) } }

        listOf("Çözüm fotoğrafı", "Çözemedim", "Çözdüm").forEach { compose.onNodeWithText(it).assertIsDisplayed() }
    }

    @Test
    fun settingsSaveStaysVisibleAndContentScrolls() {
        val state = ReviewSettingsState.Editing(ReviewSettings(50, true, LocalTime.of(18, 0)), saveFailed = true)
        val actions = ReviewSettingsActions({}, {}, {}, {}, {}, {}, {})

        compose.captureScreen("review-settings-small") {
            SmallLargeText { ReviewSettingsScreen(state, listOf(1, 3, 7, 14, 30), true, actions) }
        }

        compose.onNodeWithText("Kaydet").assertIsDisplayed()
        compose.onNodeWithText("Ayarları aç").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Üst üste 3 kez çözülen soru öğrenildi sayılır.").performScrollTo().assertIsDisplayed()
    }
}
