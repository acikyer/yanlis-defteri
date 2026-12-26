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
            vision.fallback = analysis(retake = RetakeReason.HandCovering)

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
    fun uncertainNumberIsDroppedAndOnlyFilledFieldsAreMarkedUncertain() =
        runBlocking<Unit> {
            harness.add()
            val unsure = TagField.entries.associateWith { 90 } + mapOf(TagField.NUMBER to 10, TagField.KIND to 10)
            vision.fallback = analysis(aiQuestion(topicId = null, confidence = unsure + (TagField.TOPIC to 0)))

            harness.run()

            val saved = harness.questions().single()
            assertNull(saved.questionNo)
            assertEquals(setOf(TagField.KIND), saved.uncertainFields)
        }

    @Test
    fun userRegionsKeepEngineRotationAndTakeLabelsFromTheOverlappingQuestion() =
        runBlocking<Unit> {
            val top = box(0.0, 0.0, 1.0, 0.4)
            val bottom = box(0.0, 0.6, 1.0, 1.0)
            harness.add(regions = listOf(top, bottom))
            editor.turns = 2
            // Yapay zekâ döndürme istemedi: kutusu motorun düzleminde alt taraftadır.
            vision.fallback =
                analysis(
                    aiQuestion(box = box(0.0, 0.0, 1.0, 0.4), number = 7),
                    commands = EditCommands(quarterTurns = 0, shadow = 90, contrast = 70, sharpness = 60),
                )

            harness.run()

            val saved = harness.questions()
            assertEquals(listOf(top, bottom), saved.map { it.recipe.crop })
            assertEquals(listOf(2, 2), saved.map { it.recipe.quarterTurns })
            assertEquals(listOf(true, true), saved.map { it.recipe.cropExact })
            assertEquals(listOf(90, 70, 60), saved[0].recipe.run { listOf(shadow, contrast, sharpness) })
            assertEquals(listOf(null, 7), saved.map { it.questionNo })
            assertEquals(listOf(TagState.PENDING, TagState.DONE), saved.map { it.tagState })
            assertEquals(listOf(QuestionStatus.SAVED, QuestionStatus.DRAFT), saved.map { it.status })
        }

    @Test
    fun userRegionsAreNeverSentBackForRetake() =
        runBlocking<Unit> {
            val drawn = harness.add(regions = listOf(box(0.0, 0.0, 1.0, 0.4))).single()
            editor.inspection = { RetakeReason.Blurry }
            vision.fallback = analysis(retake = RetakeReason.Unclear)

            harness.run()

            assertEquals(PhotoState.DONE, harness.photo(drawn).state)

            // Boş listede motor da çerçeve bulamazsa bütün sayfa işlenir.
            editor.frames = emptyList()
            vision.fallback = VisionOutcome.NotConfigured
            val empty = harness.add(regions = emptyList()).single()
            harness.run()

            assertEquals(PhotoState.DONE, harness.photo(empty).state)
        }

    @Test
    fun weakOverlapGivesNoLabels() =
        runBlocking<Unit> {
            harness.add(regions = listOf(box(0.0, 0.0, 1.0, 0.5)))
            vision.fallback = analysis(aiQuestion(box = box(0.0, 0.4, 1.0, 1.0)))

            harness.run()

            assertEquals(TagState.PENDING, harness.questions().single().tagState)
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
    fun severalEngineFramesStayUnlabelled() =
        runBlocking<Unit> {
            harness.add()
            editor.frames = listOf(box(0.0, 0.0, 1.0, 0.4), box(0.0, 0.5, 1.0, 0.9))
            vision.fallback = analysis(aiQuestion(box = null))

            harness.run()

            assertEquals(listOf(TagState.PENDING, TagState.PENDING), harness.questions().map { it.tagState })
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
            harness.add()
            harness.queue.onComplete = { harness.queue.release(it) }
            editor.beforeRender = { _, _ -> harness.queue.onClaimed = { error("yeniden alınmasın") } }
            harness.queue.afterComplete = { throw AssertionError("boş dönen kayıt") }

            runCatching { harness.run() }

            assertTrue(harness.storedFiles().isEmpty())

            harness.queue.onClaimed = {}
            harness.queue.afterComplete = {}
            editor.beforeRender = { _, _ -> }
            harness.queue.onComplete = { error("yazılamadı") }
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
            harness.similarity = { _, _ -> 0.9 }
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
            harness.similarity = { _, _ -> 0.89 }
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
