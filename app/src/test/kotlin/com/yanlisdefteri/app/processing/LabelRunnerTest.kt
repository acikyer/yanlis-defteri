package com.yanlisdefteri.app.processing

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.yanlisdefteri.core.ai.PhotoAnalysis
import com.yanlisdefteri.core.edit.NormRect
import com.yanlisdefteri.core.model.Subject
import com.yanlisdefteri.core.model.TagField
import com.yanlisdefteri.data.db.QuestionEntity
import com.yanlisdefteri.data.db.QuestionStatus
import com.yanlisdefteri.data.db.TagState
import com.yanlisdefteri.data.files.StoreFolder
import com.yanlisdefteri.data.question.Change
import com.yanlisdefteri.data.question.QuestionImage
import com.yanlisdefteri.data.question.QuestionPatch
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class LabelRunnerTest {
    private val harness = Harness()
    private val vision = harness.vision
    private val asked = mutableListOf<String>()
    private var image: (QuestionEntity) -> ByteArray? = { byteArrayOf(1) }
    private val cursor = MemoryLabelCursor()
    private val runner = newRunner()

    private fun newRunner() =
        LabelRunner(harness.data.questions, vision, cursor, harness.problems) {
            asked += it.id
            image(it)
        }

    private fun storedImage(question: QuestionEntity) =
        harness.data.files
            .file(question.imageFile)
            .takeIf { it.isFile }
            ?.readBytes()

    private suspend fun replaceImage(id: String) {
        val files = harness.data.files
        val question = checkNotNull(harness.data.questions.get(id))
        val image =
            QuestionImage(
                recipe = question.recipe,
                imageFile = files.write(StoreFolder.QUESTIONS, "png") { it.write(2) },
                thumbFile = files.write(StoreFolder.THUMBS, "jpg") { it.write(2) },
                widthPx = 100,
                heightPx = 50,
                textHeightPx = 20.0,
                sourceDpi = 200,
                hasColor = false,
                lowQuality = false,
                contentHash = byteArrayOf(1),
            )
        check(harness.data.questions.replaceImage(id, image))
    }

    /** Görselin ilk baytı sorunun sırasıdır; [broken] sıradakiler hep [outcome] döner. */
    private fun breakQuestions(
        ids: List<String>,
        broken: Set<Int>,
        outcome: VisionOutcome<PhotoAnalysis>,
    ) {
        image = { byteArrayOf(ids.indexOf(it.id).toByte()) }
        vision.byImage = { bytes -> outcome.takeIf { bytes[0].toInt() in broken } }
    }

    private suspend fun pending(count: Int): List<String> {
        vision.fallback = VisionOutcome.Offline
        harness.add(count)
        harness.run()
        vision.fallback = analysis()
        vision.analyzeCalls = 0
        return harness.questions().map { it.id }
    }

    private suspend fun states() = harness.questions().map { it.tagState }

    @Test
    fun labelsEveryPendingQuestionWithTheMainOneIncludingOnesAddedMeanwhile() =
        runBlocking<Unit> {
            pending(2)
            var added = false
            vision.onAnalyze = {
                if (!added) {
                    added = true
                    val main = vision.fallback
                    pending(1)
                    vision.fallback = main
                }
            }
            vision.fallback = analysis(aiQuestion(main = false, subject = Subject.ENGLISH), aiQuestion())

            val result = runner.run()

            assertEquals(LabelRunResult.COMPLETED, result)
            assertEquals(3, asked.size)
            // Sonradan eklenen ayrı partidedir; bütün defter okunur.
            val all =
                harness.data.questions
                    .observeByStatus(QuestionStatus.SAVED)
                    .first()
            assertEquals(List(3) { TagState.DONE }, all.map { it.tagState })
            assertEquals(setOf(Subject.MATH), all.map { it.subject }.toSet())
        }

    /** Yapay zekâ yanıt verdi ama kullanıcı çerçevesiyle eşleşen soru yok. */
    private suspend fun unmatchedDraft(): String {
        vision.fallback = analysis(aiQuestion(box = box(0.0, 0.4, 1.0, 1.0)))
        harness.add(regions = listOf(box(0.0, 0.0, 1.0, 0.5)))
        harness.run()
        vision.fallback = analysis()
        val question = harness.questions().single()
        assertEquals(QuestionStatus.DRAFT, question.status)
        assertEquals(TagState.PENDING, question.tagState)
        return question.id
    }

    @Test
    fun unmatchedDraftIsLabelledWithoutEnteringTheNotebook() =
        runBlocking<Unit> {
            unmatchedDraft()

            runner.run()

            val labelled = harness.questions().single()
            assertEquals(TagState.DONE, labelled.tagState)
            assertEquals(Subject.MATH, labelled.subject)
            assertEquals(QuestionStatus.DRAFT, labelled.status)
        }

    @Test
    fun labelsEnteredByHandOnAPendingDraftSurviveSavingAndLabelling() =
        runBlocking<Unit> {
            val id = unmatchedDraft()
            val patch = QuestionPatch(subject = Change(Subject.ENGLISH), questionNo = Change(12))
            check(harness.data.questions.update(listOf(id), patch))
            harness.data.questions.save(listOf(id))

            runner.run()

            val labelled = harness.questions().single()
            assertEquals(Subject.ENGLISH, labelled.subject)
            assertEquals(12, labelled.questionNo)
            assertNull(labelled.topicId)
            assertEquals(QuestionStatus.SAVED, labelled.status)
            assertEquals(TagState.DONE, labelled.tagState)
        }

    @Test
    fun withoutAMainQuestionTheFirstOneLabels() =
        runBlocking<Unit> {
            pending(1)
            vision.fallback = analysis(aiQuestion(main = false, subject = Subject.ENGLISH, topicId = null))

            runner.run()

            assertEquals(Subject.ENGLISH, harness.questions().single().subject)
        }

    private suspend fun uncertainAfterLabellingLater(
        frame: NormRect,
        regions: List<NormRect>? = null,
    ): Set<TagField> {
        harness.editor.frames = listOf(frame)
        vision.fallback = VisionOutcome.Offline
        harness.add(regions = regions)
        harness.run()
        vision.fallback = analysis()

        runner.run()

        val labelled = harness.questions().single()
        assertEquals(TagState.DONE, labelled.tagState)
        return labelled.uncertainFields
    }

    @Test
    fun labelsAddedLaterToALargeEngineFrameAllAskForACheck() =
        runBlocking<Unit> {
            assertEquals(TagField.entries.toSet(), uncertainAfterLabellingLater(box(0.0, 0.0, 1.0, 0.8)))
        }

    @Test
    fun labelsAddedLaterToASmallerEngineFrameStayCertain() =
        runBlocking<Unit> {
            assertEquals(emptySet<TagField>(), uncertainAfterLabellingLater(box(0.0, 0.0, 1.0, 0.79)))
        }

    @Test
    fun labelsAddedLaterToALargeUserFrameStayCertain() =
        runBlocking<Unit> {
            val whole = box(0.0, 0.0, 1.0, 1.0)

            assertEquals(emptySet<TagField>(), uncertainAfterLabellingLater(whole, regions = listOf(whole)))
        }

    @Test
    fun networkFailureEndsTheRunForRetryAndRejectionStopsIt() =
        runBlocking<Unit> {
            pending(3)
            val expected =
                mapOf(
                    VisionOutcome.Offline to (LabelRunResult.RETRY_LATER to 1),
                    VisionOutcome.Temporary to (LabelRunResult.RETRY_LATER to 2),
                    VisionOutcome.Refused to (LabelRunResult.STOPPED to 2),
                    VisionOutcome.Rejected to (LabelRunResult.STOPPED to 1),
                    VisionOutcome.NotConfigured to (LabelRunResult.STOPPED to 1),
                )
            expected.forEach { (outcome, result) ->
                asked.clear()
                vision.fallback = outcome

                assertEquals("$outcome", result.first, runner.run())
                assertEquals("$outcome", result.second, asked.size)
                assertEquals(List(3) { TagState.PENDING }, states())
            }
        }

    @Test
    fun unreadableAnswerNoQuestionOrMissingFileMarksFailedOnceAnotherIsLabelled() =
        runBlocking<Unit> {
            val ids = pending(4)
            val (unreadable, labelled, empty) = ids
            val missing = ids.last()
            image = { if (it.id == missing) null else byteArrayOf(1) }
            vision.analyses.addAll(
                listOf(VisionOutcome.Unreadable, VisionOutcome.Unreadable, analysis(), analysis(*emptyArray())),
            )

            assertEquals(LabelRunResult.COMPLETED, runner.run())

            val states = harness.questions().associate { it.id to it.tagState }
            assertEquals(TagState.FAILED, states[unreadable])
            assertEquals(TagState.DONE, states[labelled])
            assertEquals(TagState.FAILED, states[empty])
            assertEquals(TagState.FAILED, states[missing])
        }

    @Test
    fun brokenQuestionIsSkippedAndStaysPending() =
        runBlocking<Unit> {
            val (broken, slow) = pending(3)
            image = {
                when (it.id) {
                    broken -> error("bozuk")
                    slow -> throw OutOfMemoryError()
                    else -> byteArrayOf(1)
                }
            }

            assertEquals(LabelRunResult.COMPLETED, runner.run())
            assertEquals(listOf(TagState.PENDING, TagState.PENDING, TagState.DONE), states())
        }

    @Test
    fun leakedTimeoutSkipsOnlyThatQuestion() =
        runBlocking<Unit> {
            pending(2)
            var first = true
            vision.onAnalyze = {
                if (first) {
                    first = false
                    throw leakedTimeout()
                }
            }

            assertEquals(LabelRunResult.COMPLETED, runner.run())
            assertEquals(listOf(TagState.PENDING, TagState.DONE), states())
        }

    @Test
    fun cancellationPropagatesWithoutWriting() =
        runBlocking<Unit> {
            pending(1)
            val started = CompletableDeferred<Unit>()
            vision.onAnalyze = {
                started.complete(Unit)
                awaitCancellation()
            }
            val job = launch { runner.run() }
            started.await()

            job.cancelAndJoin()

            assertEquals(
                1,
                harness.data.questions
                    .observePendingTags()
                    .first()
                    .size,
            )
        }

    @Test
    fun imageReplacedDuringTheRunIsReadAgain() =
        runBlocking<Unit> {
            val (_, second) = pending(2)
            image = ::storedImage
            var replaced = false
            vision.onAnalyze = {
                if (!replaced) {
                    replaced = true
                    replaceImage(second)
                }
            }

            runner.run()

            assertEquals(listOf(TagState.DONE, TagState.DONE), states())
        }

    @Test
    fun fileReplacedBetweenReadingTheRecordAndTheFileIsRetried() =
        runBlocking<Unit> {
            val id = pending(1).single()
            var reads = 0
            image = {
                if (reads++ == 0) {
                    runBlocking { replaceImage(id) }
                    null
                } else {
                    storedImage(it)
                }
            }

            runner.run()

            assertEquals(listOf(TagState.DONE), states())
        }

    @Test
    fun questionDeletedOrLabelledDuringTheRunIsSkipped() =
        runBlocking<Unit> {
            val (first, deleted, labelled) = pending(3)
            vision.onAnalyze = {
                harness.data.questions.delete(listOf(deleted))
                harness.data.questions.setTagState(labelled, TagState.OFF)
            }

            assertEquals(LabelRunResult.COMPLETED, runner.run())

            assertEquals(listOf(first), asked)
            assertEquals(listOf(TagState.DONE, TagState.OFF), states())
        }

    @Test
    fun loneRefusalStaysPendingWithoutRetryAndIsAskedNextTime() =
        runBlocking<Unit> {
            val ids = pending(3)
            breakQuestions(ids, setOf(1), VisionOutcome.Refused)

            assertEquals(LabelRunResult.COMPLETED, runner.run())
            assertEquals(listOf(TagState.DONE, TagState.PENDING, TagState.DONE), states())

            vision.byImage = { null }
            runner.run()

            assertEquals(List(3) { TagState.DONE }, states())
        }

    @Test
    fun scatteredTemporaryFailuresAreSkippedAndAskForRetry() =
        runBlocking<Unit> {
            val ids = pending(4)
            breakQuestions(ids, setOf(0, 2), VisionOutcome.Temporary)

            assertEquals(LabelRunResult.RETRY_LATER, runner.run())

            assertEquals(
                listOf(TagState.PENDING, TagState.DONE, TagState.PENDING, TagState.DONE),
                states(),
            )
        }

    @Test
    fun skippedTemporaryFailureStillAsksForRetryWhenRefusalsStopTheRun() =
        runBlocking<Unit> {
            val ids = pending(3)
            image = { byteArrayOf(ids.indexOf(it.id).toByte()) }
            vision.byImage = { if (it[0].toInt() == 0) VisionOutcome.Temporary else VisionOutcome.Refused }

            assertEquals(LabelRunResult.RETRY_LATER, runner.run())
        }

    @Test
    fun twoPermanentlyBrokenQuestionsDoNotBlockTheOnesBehind() =
        runBlocking<Unit> {
            listOf(VisionOutcome.Temporary, VisionOutcome.Refused).forEach { outcome ->
                cursor.lastSkippedId = null
                harness.data.questions.delete(
                    harness.data.questions
                        .observePendingTags()
                        .first()
                        .map { it.id },
                )
                vision.byImage = { null }
                val ids = pending(4).takeLast(4)
                breakQuestions(ids, setOf(0, 1), outcome)

                runner.run()
                newRunner().run()

                val states =
                    ids.map {
                        harness.data.questions
                            .get(it)
                            ?.tagState
                    }
                assertEquals(
                    "$outcome",
                    listOf(TagState.PENDING, TagState.PENDING, TagState.DONE, TagState.DONE),
                    states,
                )
            }
        }

    @Test
    fun cursorSurvivesANewInstance() {
        val context = harness.application
        PreferencesLabelCursor(context).lastSkippedId = "soru"

        assertEquals("soru", PreferencesLabelCursor(context).lastSkippedId)
    }
}
