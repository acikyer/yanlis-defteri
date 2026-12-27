package com.yanlisdefteri.app.processing

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.yanlisdefteri.core.ai.PhotoAnalysis
import com.yanlisdefteri.core.model.PageEdge
import com.yanlisdefteri.core.model.RetakeReason
import com.yanlisdefteri.data.db.PhotoState
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class RetakeRuleFlowTest {
    private val harness = Harness()
    private val vision = harness.vision

    @Test
    fun handOverANeighbourIsIgnoredWhenTheMainQuestionIsComplete() =
        assertProcessed(analysis(aiQuestion(), aiQuestion(main = false, complete = false), retake = RetakeReason.HandCovering))

    @Test
    fun cutNeighbourIsIgnoredWhenTheMainQuestionIsComplete() =
        assertProcessed(analysis(retake = RetakeReason.EdgeCut(PageEdge.RIGHT)))

    @Test
    fun blurIsHonouredEvenWhenTheMainQuestionIsComplete() =
        assertRetaken(analysis(retake = RetakeReason.Blurry), RetakeReason.Blurry)

    @Test
    fun oneIncompleteMainQuestionOfTwoStillAsksForRetake() =
        assertRetaken(
            analysis(aiQuestion(), aiQuestion(complete = false), retake = RetakeReason.HandCovering),
            RetakeReason.HandCovering,
        )

    @Test
    fun cutEdgeWithoutAMainQuestionStillAsksForRetake() =
        assertRetaken(
            analysis(aiQuestion(main = false), retake = RetakeReason.EdgeCut(null)),
            RetakeReason.EdgeCut(null),
        )

    private fun assertProcessed(answer: VisionOutcome<PhotoAnalysis>) =
        runBlocking<Unit> {
            val id = harness.add().single()
            vision.fallback = answer

            harness.run()

            assertEquals(PhotoState.DONE, harness.photo(id).state)
            assertNull(harness.photo(id).retakeReason)
            assertEquals(1, harness.questions().size)
        }

    private fun assertRetaken(
        answer: VisionOutcome<PhotoAnalysis>,
        reason: RetakeReason,
    ) = runBlocking<Unit> {
        val id = harness.add().single()
        vision.fallback = answer

        harness.run()

        assertEquals(PhotoState.RETAKE, harness.photo(id).state)
        assertEquals(reason, harness.photo(id).retakeReason)
        assertTrue(harness.questions().isEmpty())
    }
}
