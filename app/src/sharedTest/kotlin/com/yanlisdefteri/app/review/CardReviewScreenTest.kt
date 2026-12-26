package com.yanlisdefteri.app.review

import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isHeading
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import androidx.compose.ui.test.swipeRight
import androidx.lifecycle.SavedStateHandle
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.yanlisdefteri.app.testing.captureScreen
import com.yanlisdefteri.app.ui.theme.YanlisDefteriTheme
import kotlinx.coroutines.CompletableDeferred
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class CardReviewScreenTest : CardReviewTestBase() {

    @Test
    fun frontAndBackMatchDrawing() {
        val cards = listOf(olasilik()) + (2L..7L).map { reviewCard(it) }
        val viewModel = model(FakeReviewGateway(cards))
        var suffix = "Soru görseli"
        compose.captureScreen("review-card", ready = { imageShown(suffix)() }) {
            CardReviewDestination(viewModel) { closed++ }
        }

        compose.onNodeWithText("Olasılık").assert(isHeading())
        compose.onNodeWithText("2 gün önce çözemedin").assertIsDisplayed()
        compose.onNodeWithText("1 / 7").assertIsDisplayed()
        compose.onNodeWithText("Kâğıtta çöz, sonra kaydır ya da dokun").assertIsDisplayed()
        compose.onNodeWithText("Çözüm fotoğrafı").performClick()

        compose.onNodeWithText("Senin çözüm fotoğrafın").assertIsDisplayed().assert(isHeading())
        compose.onNodeWithText("Olasılık, 25 Aralık’ta eklendi").assertIsDisplayed()
        compose.onNodeWithText("Kâğıttakiyle karşılaştır").assertIsDisplayed()
        suffix = "Çözüm görseli"
        compose.waitUntil(5_000) { imageShown(suffix)() }
        compose.onNodeWithText("Soruya dön").performClick()
        compose.onNodeWithText("2 gün önce çözemedin").assertIsDisplayed()
    }

    @Test
    fun cardBackScreenshot() {
        val viewModel = model(FakeReviewGateway(listOf(olasilik(), reviewCard(2))))
        compose.waitUntil(5_000) { viewModel.state.value is ReviewUiState.Card }
        viewModel.turn(true)

        compose.captureScreen("review-card-back", ready = imageShown("Çözüm görseli")) {
            CardReviewDestination(viewModel) { closed++ }
        }

        compose.onNodeWithText("Soruya dön").assertIsDisplayed()
    }

    @Test
    fun closeButtonLeaves() {
        show(FakeReviewGateway(listOf(reviewCard(1))))
        waitFor("1 / 1")

        compose.onNodeWithContentDescription("Kapat").performClick()

        assertEquals(1, closed)
    }

    @Test
    fun nothingDueShowsEmptyState() {
        val viewModel = model(FakeReviewGateway(emptyList()))
        compose.captureScreen("review-empty") { CardReviewDestination(viewModel) { closed++ } }

        waitFor("Bugün tekrar yok")
        compose.onNodeWithText("Ana ekrana dön").performClick()
        assertEquals(1, closed)
    }

    @Test
    fun loadFailureCanBeRetried() {
        val gateway = FakeReviewGateway(listOf(reviewCard(1))).apply { failReads = true }
        show(gateway)
        waitFor("Tekrar açılamadı")

        gateway.failReads = false
        compose.onNodeWithText("Yeniden dene").performClick()

        waitFor("1 / 1")
    }
}
