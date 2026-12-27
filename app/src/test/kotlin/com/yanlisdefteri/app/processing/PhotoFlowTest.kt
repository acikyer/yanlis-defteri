package com.yanlisdefteri.app.processing

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.yanlisdefteri.core.ai.CorrectionCheck
import com.yanlisdefteri.core.ai.EditCommands
import com.yanlisdefteri.core.edit.EditRecipe
import com.yanlisdefteri.core.model.RetakeReason
import com.yanlisdefteri.core.model.Subject
import com.yanlisdefteri.core.model.TagField
import com.yanlisdefteri.data.db.PhotoState
import com.yanlisdefteri.data.db.ProcessingStep
import com.yanlisdefteri.data.db.QuestionStatus
import com.yanlisdefteri.data.db.TagState
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class PhotoFlowTest {
    private val harness = Harness()
    private val editor = harness.editor
    private val vision = harness.vision

    @Test
    fun badPhotoAsksForRetakeWithoutCallingAssistant() =
        runBlocking<Unit> {
            val id = harness.add().single()
            editor.inspection = { RetakeReason.Glare }

            harness.run()

            assertEquals(PhotoState.RETAKE, harness.photo(id).state)
            assertEquals(RetakeReason.Glare, harness.photo(id).retakeReason)
            assertEquals(0, vision.analyzeCalls)
            assertEquals(0, editor.openSessions)
        }

    @Test
    fun assistantRetakeIsHonoured() =
        runBlocking<Unit> {
            val id = harness.add().single()
            vision.fallback = analysis(aiQuestion(complete = false), retake = RetakeReason.HandCovering)

            harness.run()

            assertEquals(RetakeReason.HandCovering, harness.photo(id).retakeReason)
            assertTrue(editor.rendered.isEmpty())
        }

    @Test
    fun forcedPhotoIsSavedAsLowQualityDespiteBothRetakeSignals() =
        runBlocking<Unit> {
            val id = harness.addForced()
            editor.inspection = { RetakeReason.Blurry }
            vision.fallback = analysis(retake = RetakeReason.Unclear)

            harness.run()

            assertEquals(PhotoState.DONE, harness.photo(id).state)
            assertTrue(harness.questions().single().lowQuality)
        }

    @Test
    fun eachMainQuestionWithABoxBecomesATaggedDraft() =
        runBlocking<Unit> {
            harness.add()
            val commands = EditCommands(shadow = 90)
            vision.fallback =
                analysis(
                    aiQuestion(box = box(0.0, 0.0, 1.0, 0.4), number = 1),
                    aiQuestion(box = box(0.0, 0.5, 1.0, 0.9), number = 2),
                    aiQuestion(main = false, number = 3),
                    aiQuestion(box = null, number = 4),
                    commands = commands,
                )

            harness.run()

            val saved = harness.questions()
            assertEquals(listOf(1, 2), saved.map { it.questionNo })
            assertEquals(listOf(box(0.0, 0.0, 1.0, 0.4), box(0.0, 0.5, 1.0, 0.9)), saved.map { it.recipe.crop })
            assertEquals(listOf(90, 90), saved.map { it.recipe.shadow })
            assertEquals(Subject.MATH, saved[0].subject)
            assertEquals("mat.uslu-ifadeler", saved[0].topicId)
            assertEquals(setOf(TagState.DONE), saved.map { it.tagState }.toSet())
            assertEquals(setOf(QuestionStatus.DRAFT), saved.map { it.status }.toSet())
        }

    @Test
    fun uncertainNumberIsDroppedAndOnlyFilledFieldsAndTheUnknownTopicAreMarkedUncertain() =
        runBlocking<Unit> {
            harness.add()
            val unsure = TagField.entries.associateWith { 90 } + mapOf(TagField.NUMBER to 10, TagField.KIND to 10)
            vision.fallback = analysis(aiQuestion(topicId = null, confidence = unsure + (TagField.TOPIC to 0)))

            harness.run()

            val saved = harness.questions().single()
            assertNull(saved.questionNo)
            assertEquals(setOf(TagField.KIND, TagField.TOPIC), saved.uncertainFields)
        }

    @Test
    fun unknownTopicAsksForACheckWhenOnlyTheUserKnowsTheSubject() =
        runBlocking<Unit> {
            harness.add(subject = Subject.SCIENCE)
            val unsure = TagField.entries.associateWith { 90 } + mapOf(TagField.SUBJECT to 0, TagField.TOPIC to 0)
            vision.fallback = analysis(aiQuestion(subject = null, topicId = null, confidence = unsure))

            harness.run()

            val saved = harness.questions().single()
            assertEquals(Subject.SCIENCE, saved.subject)
            assertEquals(setOf(TagField.TOPIC), saved.uncertainFields)
        }

    @Test
    fun aSingleRefusalKeepsCallingButTwoInARowStop() =
        runBlocking<Unit> {
            harness.add(3)
            vision.analyses.addAll(listOf(VisionOutcome.Refused, analysis()))
            harness.run()
            assertEquals(3, vision.analyzeCalls)

            vision.analyzeCalls = 0
            vision.fallback = VisionOutcome.Refused
            harness.add(3)
            harness.run()
            assertEquals(2, vision.analyzeCalls)
        }

    @Test
    fun unboxedMainQuestionLabelsTheOnlyEngineFrame() =
        runBlocking<Unit> {
            harness.add()
            vision.fallback = analysis(aiQuestion(box = null), commands = EditCommands(quarterTurns = 1))

            harness.run()

            val saved = harness.questions().single()
            assertEquals(listOf(1), editor.regionTurns)
            assertEquals(1, saved.recipe.quarterTurns)
            assertEquals(editor.frames.single(), saved.recipe.crop)
            assertEquals(TagState.DONE, saved.tagState)
        }

    @Test
    fun labelsOnAnEngineFrameCoveringMostOfThePhotoAllAskForACheck() =
        runBlocking<Unit> {
            harness.add()
            editor.frames = listOf(box(0.0, 0.0, 1.0, 0.8))
            vision.fallback = analysis(aiQuestion(box = null))

            harness.run()

            val saved = harness.questions().single()
            assertEquals(TagState.DONE, saved.tagState)
            assertEquals(TagField.entries.toSet(), saved.uncertainFields)
        }

    @Test
    fun labelsOnASmallerEngineFrameStayCertain() =
        runBlocking<Unit> {
            harness.add()
            editor.frames = listOf(box(0.0, 0.0, 1.0, 0.79))
            vision.fallback = analysis(aiQuestion(box = null))

            harness.run()

            assertEquals(emptySet<TagField>(), harness.questions().single().uncertainFields)
        }

    @Test
    fun severalEngineFramesStayUnlabelled() =
        runBlocking<Unit> {
            harness.add()
            editor.frames = listOf(box(0.0, 0.0, 1.0, 0.4), box(0.0, 0.5, 1.0, 0.9))
            vision.fallback = analysis(aiQuestion(box = null))

            harness.run()

            assertEquals(listOf(TagState.PENDING, TagState.PENDING), harness.questions().map { it.tagState })
            assertEquals(listOf(QuestionStatus.DRAFT, QuestionStatus.DRAFT), harness.questions().map { it.status })
        }

    @Test
    fun withoutAnalysisEveryEngineFrameIsSavedToTheNotebookAsPending() =
        runBlocking<Unit> {
            harness.add(subject = Subject.SCIENCE)
            editor.turns = 3
            editor.frames = listOf(box(0.0, 0.0, 1.0, 0.4), box(0.0, 0.5, 1.0, 0.9))
            vision.fallback = VisionOutcome.Offline

            harness.run()

            val saved = harness.questions()
            assertEquals(editor.frames, saved.map { it.recipe.crop })
            assertEquals(listOf(3, 3), saved.map { it.recipe.quarterTurns })
            assertEquals(setOf(QuestionStatus.SAVED), saved.map { it.status }.toSet())
            assertEquals(setOf(TagState.PENDING), saved.map { it.tagState }.toSet())
            assertEquals(setOf(Subject.SCIENCE), saved.map { it.subject }.toSet())
            assertEquals(0, vision.checkCalls)
        }

    @Test
    fun withoutAssistantLabelsAreOffAndStayDraft() =
        runBlocking<Unit> {
            harness.add()
            vision.fallback = VisionOutcome.NotConfigured

            harness.run()

            val saved = harness.questions().single()
            assertEquals(TagState.OFF, saved.tagState)
            assertEquals(QuestionStatus.DRAFT, saved.status)
        }

    @Test
    fun noFrameAsksForRetakeUnlessForced() =
        runBlocking<Unit> {
            editor.frames = emptyList()
            vision.fallback = VisionOutcome.NotConfigured
            val plain = harness.add().single()

            harness.run()

            assertEquals(RetakeReason.NoQuestion, harness.photo(plain).retakeReason)

            val forced = harness.addForced()
            harness.run()

            assertEquals(PhotoState.DONE, harness.photo(forced).state)
            assertEquals(EditRecipe(), harness.questions().single().recipe)
        }

    @Test
    fun twoNetworkFailuresOrOneRejectionStopCallsForTheRun() =
        runBlocking<Unit> {
            harness.add(3)
            vision.analyses.addAll(listOf(VisionOutcome.Offline, VisionOutcome.Temporary))
            harness.run()
            assertEquals(2, vision.analyzeCalls)

            vision.analyzeCalls = 0
            vision.analyses.add(VisionOutcome.Rejected)
            harness.add(2)
            harness.run()
            assertEquals(1, vision.analyzeCalls)
        }

    @Test
    fun successResetsTheFailureCount() =
        runBlocking<Unit> {
            harness.add(4)
            vision.analyses.addAll(listOf(VisionOutcome.Offline, analysis(), VisionOutcome.Offline))

            harness.run()

            assertEquals(4, vision.analyzeCalls)
        }

    @Test
    fun rejectedCheckRefinesOnceAndReplacesTheFirstFiles() =
        runBlocking<Unit> {
            harness.add()
            val commands = EditCommands(quarterTurns = 1)
            vision.checkFallback = VisionOutcome.Success(CorrectionCheck(false, commands))

            harness.run()

            val saved = harness.questions().single()
            assertEquals(1, vision.checkCalls)
            assertEquals(2, editor.rendered.size)
            assertEquals(commands.refine(editor.rendered[0]), saved.recipe)
            assertEquals(1, editor.maxOpenRenders)
            assertEquals(
                setOf(saved.imageFile, saved.thumbFile).map { it.substringAfter('/') }.toSet(),
                harness.storedFiles().toSet(),
            )
            assertEquals(2, harness.storedFiles().size)
        }

    @Test
    fun failedCheckOrSecondRenderKeepsTheFirstResult() =
        runBlocking<Unit> {
            val wrong = VisionOutcome.Success(CorrectionCheck(false, EditCommands(quarterTurns = 1)))
            val failures: List<() -> Unit> =
                listOf(
                    { vision.onCheck = { error("kontrol") } },
                    { editor.checkImage = { throw OutOfMemoryError() } },
                    { editor.beforeRender = { _, recipe -> check(recipe.quarterTurns == 0) } },
                    { editor.beforeRender = { _, recipe -> if (recipe.quarterTurns != 0) throw leakedTimeout() } },
                )
            failures.forEach { arrange ->
                vision.onCheck = {}
                editor.checkImage = { byteArrayOf(2) }
                editor.beforeRender = { _, _ -> }
                vision.checkFallback = wrong
                arrange()
                val id = harness.add().single()

                harness.run()

                assertEquals(PhotoState.DONE, harness.photo(id).state)
                assertEquals(
                    0,
                    harness
                        .questions()
                        .last()
                        .recipe.quarterTurns,
                )
                assertEquals(0, editor.openRenders)
            }
        }

    @Test
    fun checkOutcomeFeedsTheCircuit() =
        runBlocking<Unit> {
            harness.add(3)
            vision.checkFallback = VisionOutcome.Rejected

            harness.run()

            assertEquals(1, vision.analyzeCalls)
            assertEquals(1, vision.checkCalls)
        }

    @Test
    fun oneUnrenderableQuestionFailsThePhotoAndLeavesNoFiles() =
        runBlocking<Unit> {
            val id = harness.add(regions = listOf(box(0.0, 0.0, 1.0, 0.4), box(0.0, 0.5, 1.0, 0.9))).single()
            editor.beforeRender = { _, recipe -> check(recipe.crop?.top == 0.0) }

            harness.run()

            assertEquals(PhotoState.FAILED, harness.photo(id).state)
            assertTrue(harness.storedFiles().isEmpty())
        }

    @Test
    fun emptyOrFailedCompleteDeletesTheFiles() =
        runBlocking<Unit> {
            val id = harness.add().single()
            // PROCESSING olmayan fotoğrafta complete hiçbir şey yazmaz, boş döner.
            harness.queue.onComplete = { harness.queue.markRetake(it, RetakeReason.Blurry) }

            harness.run()

            assertEquals(listOf(id), harness.queue.completeCalls)
            assertTrue(harness.questions().isEmpty())
            assertTrue(harness.storedFiles().isEmpty())

            harness.queue.onComplete = { error("yazılamadı") }
            harness.add()
            harness.run()

            assertTrue(harness.storedFiles().isEmpty())
        }

    @Test
    fun errorAfterTheRecordIsWrittenKeepsTheFiles() =
        runBlocking<Unit> {
            val id = harness.add().single()
            harness.queue.afterComplete = { error("eski dosya silinemedi") }

            harness.run()

            assertEquals(PhotoState.DONE, harness.photo(id).state)
            assertEquals(2, harness.storedFiles().size)
        }

    @Test
    fun similarSavedQuestionIsMarkedAsDuplicate() =
        runBlocking<Unit> {
            vision.fallback = VisionOutcome.Offline
            editor.hash = { _, _ -> byteArrayOf(5) }
            harness.similarity = { _, _ -> 0.1 }
            harness.add(2)

            harness.run()

            val (first, second) = harness.questions()
            assertNull(first.duplicateOfId)
            assertEquals(first.id, second.duplicateOfId)
        }

    @Test
    fun lessSimilarQuestionIsNotMarkedAndSearchErrorKeepsThePhotoDone() =
        runBlocking<Unit> {
            vision.fallback = VisionOutcome.Offline
            harness.similarity = { _, _ -> 0.09 }
            harness.add(2)
            harness.run()
            assertTrue(harness.questions().all { it.duplicateOfId == null })

            harness.similarity = { _, _ -> error("özet bozuk") }
            val id = harness.add().single()
            harness.run()

            assertEquals(PhotoState.DONE, harness.photo(id).state)
            assertEquals(ProcessingStep.WAITING, harness.photo(id).step)
        }
}
