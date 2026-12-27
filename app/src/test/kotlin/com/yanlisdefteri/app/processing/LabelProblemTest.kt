package com.yanlisdefteri.app.processing

import android.content.Context
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.yanlisdefteri.app.settings.ConnectionSettings
import com.yanlisdefteri.core.ai.PhotoAnalysis
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith

private val failures =
    mapOf(
        VisionOutcome.Offline to LabelProblem.OFFLINE,
        VisionOutcome.Rejected to LabelProblem.REJECTED,
        VisionOutcome.Temporary to LabelProblem.SERVER,
        VisionOutcome.Unreadable to LabelProblem.UNREADABLE,
        VisionOutcome.Refused to LabelProblem.UNREADABLE,
    )

@RunWith(AndroidJUnit4::class)
class LabelProblemTest {
    private val harness = Harness()
    private val vision = harness.vision
    private val labeller =
        LabelRunner(harness.data.questions, vision, MemoryLabelCursor(), harness.problems) { byteArrayOf(1) }

    private suspend fun latest() = harness.problems.latest.first()

    @Test
    fun photoAnalysisKeepsTheReasonWhileAnotherQuestionWaits() =
        runBlocking<Unit> {
            failures.forEach { (outcome, problem) ->
                vision.fallback = outcome
                harness.add()
                harness.run()
                assertEquals(problem, latest())
            }

            vision.fallback = analysis()
            harness.add()
            harness.run()

            assertEquals(failures.values.last(), latest())
        }

    @Test
    fun labellingKeepsTheReasonAndClearsItOnceNothingWaits() =
        runBlocking<Unit> {
            vision.fallback = VisionOutcome.Offline
            harness.add()
            harness.run()

            failures.forEach { (outcome, problem) ->
                vision.fallback = outcome
                labeller.run()
                assertEquals(problem, latest())
            }
            vision.fallback = analysis()
            labeller.run()

            assertNull(latest())
        }

    @Test
    fun anAnswerWithoutAQuestionIsNotASuccess() =
        runBlocking<Unit> {
            vision.fallback = VisionOutcome.Offline
            harness.add()
            harness.run()
            vision.fallback = analysis(questions = emptyArray())

            labeller.run()

            assertEquals(LabelProblem.UNREADABLE, latest())
        }

    @Test
    fun oneSuccessfulLabelKeepsTheReasonOfTheQuestionStillWaiting() =
        runBlocking<Unit> {
            vision.fallback = VisionOutcome.Offline
            harness.add(2)
            harness.run()
            vision.analyses.add(VisionOutcome.Temporary)
            vision.fallback = analysis()

            labeller.run()

            val waiting = harness.data.questions.observePendingTags()
            assertEquals(1, waiting.first().size)
            assertEquals(LabelProblem.SERVER, latest())
        }

    private fun reasonDuringSecondRequest(
        outcome: VisionOutcome<PhotoAnalysis>,
        expected: LabelProblem?,
    ) = runBlocking<Unit> {
        vision.fallback = outcome
        harness.add(2)
        harness.run()
        vision.fallback = analysis()
        val seen = mutableListOf<LabelProblem?>()
        vision.onAnalyze = { seen += latest() }

        labeller.run()

        assertEquals(2, seen.size)
        assertEquals(expected, seen.last())
    }

    @Test
    fun anAnswerForgetsThatTheServerWasUnreachable() = reasonDuringSecondRequest(VisionOutcome.Offline, null)

    @Test
    fun anAnswerForgetsTheRejection() = reasonDuringSecondRequest(VisionOutcome.Rejected, null)

    @Test
    fun anAnswerKeepsTheServerReasonUntilTheRunEnds() {
        reasonDuringSecondRequest(VisionOutcome.Temporary, LabelProblem.SERVER)
    }

    @Test
    fun aNewPhotoAnswerForgetsThatTheServerWasUnreachable() =
        runBlocking<Unit> {
            vision.fallback = VisionOutcome.Offline
            harness.add()
            harness.run()
            vision.fallback = analysis()

            harness.add()
            harness.run()

            assertNull(latest())
        }

    @Test
    fun theCheckRoundIsNotTheReasonOfTheLabel() =
        runBlocking<Unit> {
            vision.fallback = VisionOutcome.Temporary
            harness.add()
            harness.run()
            vision.fallback = analysis()
            vision.checkFallback = VisionOutcome.Rejected

            harness.add()
            harness.run()

            assertEquals(1, vision.checkCalls)
            assertEquals(LabelProblem.SERVER, latest())
        }

    @Test
    fun aReasonLeftByDeletedQuestionsIsForgottenByTheNextPhoto() =
        runBlocking<Unit> {
            harness.problems.record(VisionOutcome.Rejected, harness.problems.generation)
            var duringAnalysis: LabelProblem? = LabelProblem.REJECTED
            vision.onAnalyze = { duringAnalysis = latest() }

            harness.add()
            harness.run()

            assertNull(duringAnalysis)
            assertNull(latest())
        }

    @Test
    fun aRunThatLeavesNothingWaitingKeepsNoReason() =
        runBlocking<Unit> {
            vision.fallback = VisionOutcome.Offline
            harness.editor.beforeRender = { _, _ -> error("çizilemedi") }
            harness.add()

            harness.run()

            assertNull(latest())
        }

    @Test
    fun aRequestStartedBeforeTheSettingsChangedDoesNotBringTheReasonBack() =
        runBlocking<Unit> {
            vision.fallback = VisionOutcome.Rejected
            vision.onAnalyze = { harness.problems.clear() }
            harness.add()

            harness.run()
            assertNull(latest())

            labeller.run()
            assertNull(latest())
        }

    @Test
    fun theReasonSurvivesTheProcess() =
        runBlocking<Unit> {
            harness.problems.record(VisionOutcome.Rejected, harness.problems.generation)
            val context: Context = harness.application

            assertEquals(LabelProblem.REJECTED, PreferencesLabelProblemStore(context).latest.first())
        }

    @Test
    fun savingANewConnectionForgetsTheReason() =
        runBlocking<Unit> {
            val earlier = PreferencesLabelProblemStore(harness.application)
            earlier.record(VisionOutcome.Rejected, earlier.generation)
            val container = harness.application.container
            assertEquals(LabelProblem.REJECTED, container.processing.labelProblem.first())

            container.settingsDependencies.connectionStore
                // Anahtar yazmak Robolectric'te bulunmayan Keystore ister.
                .save(ConnectionSettings("https://ornek.invalid", model = "model"))

            assertNull(container.processing.labelProblem.first())
        }
}
