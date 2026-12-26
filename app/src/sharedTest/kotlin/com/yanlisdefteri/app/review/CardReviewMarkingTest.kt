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
class CardReviewMarkingTest : CardReviewTestBase() {

    @Test
    fun buttonsRecordResultsAndShowSummary() {
        val gateway = FakeReviewGateway(listOf(reviewCard(1), reviewCard(2)))
        show(gateway)
        waitFor("İlk tekrar")
        compose.onNodeWithText("Çözüm fotoğrafı").assertDoesNotExist()

        compose.onNodeWithText("Çözdüm").performClick()
        waitFor("2 / 2")
        compose.onNodeWithText("Çözemedim").performClick()

        waitFor("Bekleyen tekrar bitti")
        compose.onNodeWithText("Çözdüğün: 1, çözemediğin: 1").assertIsDisplayed()
        compose.onNodeWithText("Devam et").assertDoesNotExist()
        compose.onNodeWithText("Ana ekrana dön").performClick()
        assertEquals(listOf(1L to true, 2L to false), gateway.records)
        assertEquals(1, closed)
    }

    @Test
    fun swipeRightAndLeftMarkTheCard() {
        val gateway = FakeReviewGateway(listOf(reviewCard(1), reviewCard(2), reviewCard(3)))
        show(gateway)
        waitFor("1 / 3")

        compose.onNodeWithTag(CARD_TAG).performTouchInput { swipeRight() }
        waitFor("2 / 3")
        compose.onNodeWithTag(CARD_TAG).performTouchInput { swipeLeft() }
        waitFor("3 / 3")

        assertEquals(listOf(1L to true, 2L to false), gateway.records)
    }

    @Test
    fun shortSwipeReturnsWithoutMarkingAndBackFaceSwipes() {
        val gateway = FakeReviewGateway(listOf(reviewCard(1, withSolution = true), reviewCard(2)))
        show(gateway)
        waitFor("1 / 2")

        compose.onNodeWithTag(CARD_TAG).performTouchInput { swipeRight(startX = centerX, endX = centerX + width * 0.2f) }
        compose.waitForIdle()
        assertEquals(emptyList<Pair<Long, Boolean>>(), gateway.records)

        compose.onNodeWithText("Çözüm fotoğrafı").performClick()
        compose.onNodeWithTag(CARD_TAG).performTouchInput { swipeRight() }
        waitFor("2 / 2")
        assertEquals(listOf(1L to true), gateway.records)
    }

    @Test
    fun secondMarkIsIgnoredWhileSaving() {
        val gateway = FakeReviewGateway(listOf(reviewCard(1), reviewCard(2)))
        val gate = CompletableDeferred<Unit>().also { gateway.writeGate = it }
        show(gateway)
        waitFor("1 / 2")

        compose.onNodeWithText("Çözdüm").performClick()
        compose.onNodeWithText("Çözdüm").assertIsNotEnabled()
        compose.onNodeWithText("Çözemedim").assertIsNotEnabled().performClick()
        compose.onNodeWithTag(CARD_TAG).performTouchInput { swipeLeft() }
        compose.runOnIdle { gate.complete(Unit) }

        waitFor("2 / 2")
        assertEquals(listOf(1L to true), gateway.records)
    }

    @Test
    fun failedSaveKeepsCardAndAllowsRetry() {
        val gateway = FakeReviewGateway(listOf(reviewCard(1), reviewCard(2))).apply { failWrites = true }
        show(gateway)
        waitFor("1 / 2")

        compose.onNodeWithText("Çözdüm").performClick()
        waitFor("Kaydedilemedi. Yeniden işaretle.")
        compose.onNodeWithText("1 / 2").assertIsDisplayed()

        gateway.failWrites = false
        compose.onNodeWithText("Çözdüm").assertIsEnabled().performClick()
        waitFor("2 / 2")
        compose.onNodeWithText("Kaydedilemedi. Yeniden işaretle.").assertDoesNotExist()
        assertEquals(listOf(1L to true), gateway.records)
    }

    @Test
    fun reachedGoalOffersAnotherSession() {
        val gateway = FakeReviewGateway((1L..3L).map { reviewCard(it) })
        show(gateway, goal = 2)
        waitFor("1 / 2")
        compose.onNodeWithText("Çözdüm").performClick()
        waitFor("2 / 2")
        compose.onNodeWithText("Çözdüm").performClick()
        waitFor("Bugünkü hedef tamam")

        compose.onNodeWithText("Devam et").performClick()

        waitFor("1 / 1")
        compose.onNodeWithText("Konu 3").assertIsDisplayed()
    }
}
