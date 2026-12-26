package com.yanlisdefteri.app.review

import androidx.activity.OnBackPressedDispatcher
import androidx.activity.compose.LocalOnBackPressedDispatcherOwner
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.isHeading
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.yanlisdefteri.app.testing.awaiting
import com.yanlisdefteri.app.testing.captureScreen
import com.yanlisdefteri.app.ui.theme.YanlisDefteriTheme
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class CardReviewScreenTest : CardReviewTestBase() {

    @Test
    fun frontAndBackMatchDrawing() {
        val cards = listOf(olasilik()) + (2..7).map { reviewCard("$it") }
        val viewModel = model(FakeReviewGateway(cards))
        var suffix = "Soru görseli"
        compose.captureScreen("review-card", prepare = compose.awaiting { imageShown(suffix)() }) {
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
        val viewModel = model(FakeReviewGateway(listOf(olasilik(), reviewCard("2"))))
        compose.waitUntil(5_000) { viewModel.state.value is ReviewUiState.Card }
        viewModel.turn(true)

        compose.captureScreen("review-card-back", prepare = compose.awaiting(imageShown("Çözüm görseli"))) {
            CardReviewDestination(viewModel) { closed++ }
        }

        compose.onNodeWithText("Soruya dön").assertIsDisplayed()
    }

    @Test
    fun closeButtonLeaves() {
        show(FakeReviewGateway(listOf(reviewCard("1"))))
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
        val gateway = FakeReviewGateway(listOf(reviewCard("1"))).apply { failReads = true }
        show(gateway)
        waitFor("Tekrar açılamadı")

        gateway.failReads = false
        compose.onNodeWithText("Yeniden dene").performClick()

        waitFor("1 / 1")
    }

    @Test
    fun secondCloseIsIgnored() {
        show(FakeReviewGateway(listOf(reviewCard("1"))))
        waitFor("1 / 1")

        compose.onNodeWithContentDescription("Kapat").performClick()
        compose.onNodeWithContentDescription("Kapat").performClick()

        assertEquals(1, closed)
    }

    @Test
    fun systemBackTurnsToFrontThenCloses() {
        val viewModel = model(FakeReviewGateway(listOf(olasilik())))
        lateinit var back: OnBackPressedDispatcher
        compose.setContent {
            back = checkNotNull(LocalOnBackPressedDispatcherOwner.current).onBackPressedDispatcher
            YanlisDefteriTheme { CardReviewDestination(viewModel) { closed++ } }
        }
        waitFor("1 / 1")
        compose.onNodeWithText("Çözüm fotoğrafı").performClick()
        waitFor("Soruya dön")

        compose.runOnUiThread { back.onBackPressed() }
        waitFor("2 gün önce çözemedin")
        assertEquals(0, closed)
        compose.runOnUiThread { back.onBackPressed() }
        compose.waitForIdle()

        assertEquals(1, closed)
    }

    @Test
    fun resumeOnANewDayOpensNewSession() {
        val gateway = FakeReviewGateway(emptyList())
        var day = TEST_DAY
        val viewModel = CardReviewViewModel(SavedStateHandle(), gateway, FakeSettingsGateway()) { day }
        lateinit var lifecycle: LifecycleRegistry
        val owner =
            object : LifecycleOwner {
                override val lifecycle: Lifecycle get() = lifecycle
            }
        compose.runOnUiThread {
            lifecycle = LifecycleRegistry(owner)
            lifecycle.currentState = Lifecycle.State.RESUMED
        }
        compose.setContent {
            CompositionLocalProvider(LocalLifecycleOwner provides owner) {
                YanlisDefteriTheme { CardReviewDestination(viewModel) { closed++ } }
            }
        }
        waitFor("Bugün tekrar yok")
        val card = reviewCard("1")
        gateway.stored["1"] = card
        gateway.due += "1"
        day = TEST_DAY.plusDays(1)

        compose.runOnUiThread {
            lifecycle.currentState = Lifecycle.State.STARTED
            lifecycle.currentState = Lifecycle.State.RESUMED
        }

        waitFor("1 / 1")
    }
}
