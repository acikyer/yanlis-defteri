package com.yanlisdefteri.app.review

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import androidx.compose.ui.test.swipeRight
import androidx.compose.ui.test.swipeUp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.yanlisdefteri.app.testing.drawnQuestion
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class CardReviewGestureTest : CardReviewTestBase() {
    @Test
    fun swipeRightAndLeftMarkTheCard() {
        val gateway = FakeReviewGateway(listOf(reviewCard("1"), reviewCard("2"), reviewCard("3")))
        show(gateway)
        waitFor("1 / 3")

        compose.onNodeWithTag(CARD_TAG).performTouchInput { swipeRight() }
        waitFor("2 / 3")
        compose.onNodeWithTag(CARD_TAG).performTouchInput { swipeLeft() }
        waitFor("3 / 3")

        assertEquals(listOf("1" to true, "2" to false), gateway.records)
    }

    @Test
    fun shortSwipeReturnsWithoutMarkingAndBackFaceSwipes() {
        val gateway = FakeReviewGateway(listOf(reviewCard("1", withSolution = true), reviewCard("2")))
        show(gateway)
        waitFor("1 / 2")

        compose.onNodeWithTag(CARD_TAG).performTouchInput { swipeRight(startX = centerX, endX = centerX + width * 0.2f) }
        compose.waitForIdle()
        assertEquals(emptyList<Pair<String, Boolean>>(), gateway.records)

        compose.onNodeWithText("Çözüm fotoğrafı").performClick()
        compose.onNodeWithTag(CARD_TAG).performTouchInput { swipeRight() }
        waitFor("2 / 2")
        assertEquals(listOf("1" to true), gateway.records)
    }

    @Test
    fun cancelledDragReturnsWithoutMarking() {
        val gateway = FakeReviewGateway(listOf(reviewCard("1"), reviewCard("2")))
        show(gateway)
        waitFor("1 / 2")

        compose.onNodeWithTag(CARD_TAG).performTouchInput {
            down(center)
            moveBy(Offset(width * 0.6f, 0f))
            cancel()
        }
        compose.waitForIdle()

        assertEquals(emptyList<Pair<String, Boolean>>(), gateway.records)
        compose.onNodeWithText("1 / 2").assertIsDisplayed()
    }

    @Test
    fun newSwipeStopsTheReturnAnimation() {
        val gateway = FakeReviewGateway(listOf(reviewCard("1"), reviewCard("2")))
        show(gateway)
        waitFor("1 / 2")
        compose.mainClock.autoAdvance = false
        val card = compose.onNodeWithTag(CARD_TAG)
        card.performTouchInput { swipeRight(startX = centerX, endX = centerX + width * 0.3f) }
        compose.mainClock.advanceTimeByFrame()

        card.performTouchInput {
            down(center)
            moveBy(Offset(width * 0.45f, 0f))
        }
        compose.mainClock.advanceTimeBy(2_000)
        card.performTouchInput { up() }
        compose.mainClock.autoAdvance = true

        waitFor("2 / 2")
        assertEquals(listOf("1" to true), gateway.records)
    }

    @Test
    fun longQuestionScrollsInsideTheCard() {
        val long = reviewCard("1").copy(image = File(drawnQuestion("uzun-soru", height = 3000)))
        val gateway = FakeReviewGateway(listOf(long))
        show(gateway)
        compose.waitUntil(5_000) { imageShown("Soru görseli")() }
        val scroll = compose.onNode(hasScrollAction() and hasAnyAncestor(hasTestTag(CARD_TAG)))

        scroll.performTouchInput { swipeUp(startY = centerY, endY = top) }
        compose.waitForIdle()

        val range = scroll.fetchSemanticsNode().config[SemanticsProperties.VerticalScrollAxisRange]
        assertTrue(range.value() > 0f)
        assertEquals(emptyList<Pair<String, Boolean>>(), gateway.records)
    }
}
