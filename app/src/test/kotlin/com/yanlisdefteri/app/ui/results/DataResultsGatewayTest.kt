package com.yanlisdefteri.app.ui.results

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.yanlisdefteri.app.processing.LabelProblem
import com.yanlisdefteri.core.curriculum.CurriculumParser
import com.yanlisdefteri.core.edit.EditRecipe
import com.yanlisdefteri.core.model.RetakeReason
import com.yanlisdefteri.core.model.Subject
import com.yanlisdefteri.core.model.TagField
import com.yanlisdefteri.data.DataContainer
import com.yanlisdefteri.data.db.DuplicateDecision
import com.yanlisdefteri.data.db.PhotoSource
import com.yanlisdefteri.data.db.PhotoState
import com.yanlisdefteri.data.db.QuestionStatus
import com.yanlisdefteri.data.db.ReviewSource
import com.yanlisdefteri.data.db.TagState
import com.yanlisdefteri.data.files.StoreFolder
import com.yanlisdefteri.data.question.AiTags
import com.yanlisdefteri.data.question.NewQuestion
import com.yanlisdefteri.data.question.QuestionImage
import com.yanlisdefteri.data.queue.NewPhoto
import com.yanlisdefteri.data.queue.PhotoQueueRepository
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.yield
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

private const val TOPIC = "mat.uslu-ifadeler"

@RunWith(AndroidJUnit4::class)
class DataResultsGatewayTest {
    // Robolectric her testte uygulama klasörünü yeniler; saat İstanbul'da ertesi güne düşer.
    private val clock = Clock.fixed(Instant.parse("2026-12-25T22:30:00Z"), ZoneOffset.ofHours(3))
    private val data = DataContainer.create(ApplicationProvider.getApplicationContext<Context>(), clock)
    private val queue = data.photoQueue

    private val resubmit =
        object : PhotoResubmit {
            override suspend fun forceKeep(photoId: String) = queue.forceKeep(photoId)

            override suspend fun retry(photoId: String) = queue.retry(photoId)
        }

    private val gateway = gateway()

    private fun gateway(
        photoQueue: PhotoQueueRepository = queue,
        resubmit: PhotoResubmit = this.resubmit,
        labelProblem: LabelProblem? = null,
    ) = DataResultsGateway(
        data.questions,
        photoQueue,
        data.reviews,
        data.files,
        flowOf(CurriculumParser.bundled()),
        resubmit,
        clock,
        flowOf(labelProblem),
    )

    private fun file(folder: StoreFolder) = data.files.write(folder, "jpg") { it.write(1) }

    private suspend fun enqueue(replaces: String? = null): String =
        queue.enqueue(listOf(NewPhoto(file(StoreFolder.ORIGINALS), PhotoSource.CAMERA, replacesPhotoId = replaces))).single()

    private fun question() =
        NewQuestion(
            QuestionImage(
                recipe = EditRecipe(),
                imageFile = file(StoreFolder.QUESTIONS),
                thumbFile = file(StoreFolder.THUMBS),
                widthPx = 900,
                heightPx = 600,
                textHeightPx = 30.0,
                sourceDpi = 300,
                hasColor = false,
                lowQuality = false,
                contentHash = byteArrayOf(1, 2, 3),
            ),
            AiTags(subject = Subject.MATH, topicId = TOPIC),
        )

    private suspend fun process(): String {
        val photo = checkNotNull(queue.claimNext())
        return queue.complete(photo.id, listOf(question())).single()
    }

    private suspend fun addDraft(): String {
        enqueue()
        return process()
    }

    private suspend fun retake(reason: RetakeReason): String {
        val id = enqueue()
        checkNotNull(queue.claimNext())
        queue.markRetake(id, reason)
        return id
    }

    private suspend fun snapshot() = gateway.observe().first()

    @Test
    fun snapshotCarriesTheReasonLabelsAreWaiting() =
        runBlocking {
            val snapshot = gateway(labelProblem = LabelProblem.SERVER).observe().first()

            assertEquals(LabelProblem.SERVER, snapshot.labelProblem)
        }

    @Test
    fun draftsAreSavedOnceEvenWhenSaveIsRepeated() =
        runBlocking {
            val first = addDraft()
            val second = addDraft()

            val drafts = snapshot().drafts
            assertEquals(listOf(first, second), drafts.map { it.id })
            assertEquals("Üslü İfadeler", drafts.first().topicName)
            assertTrue(File(drafts.first().imagePath).let { it.isAbsolute && it.exists() })
            assertTrue(drafts.first().imagePath.contains("thumbs"))

            gateway.saveAll(listOf(first, second))
            gateway.saveAll(listOf(first, second))
            gateway.discardDraft(first)

            assertTrue(snapshot().drafts.isEmpty())
            assertEquals(
                2,
                data.questions
                    .observeByStatus(QuestionStatus.SAVED)
                    .first()
                    .size,
            )
        }

    @Test
    fun draftNeedsCheckOnlyWhenTheSubjectIsUncertainAndLabelled() =
        runBlocking {
            addDraft()
            assertFalse(snapshot().drafts.single().needsCheck)
            val entity =
                data.questions
                    .observeByStatus(QuestionStatus.DRAFT)
                    .first()
                    .single()
            val curriculum = CurriculumParser.bundled()
            val unsure = entity.copy(uncertainFields = setOf(TagField.SUBJECT))

            assertTrue(unsure.toDraft(curriculum, data.files).needsCheck)
            assertFalse(unsure.copy(tagState = TagState.PENDING).toDraft(curriculum, data.files).needsCheck)
            assertFalse(entity.copy(uncertainFields = setOf(TagField.TOPIC)).toDraft(curriculum, data.files).needsCheck)
        }

    @Test
    fun retakeShowsCoreReasonAndRetakenPhotoIsHidden() =
        runBlocking {
            val old = retake(RetakeReason.Blurry)
            val row = snapshot().failed.single()
            assertEquals(RetakeReason.Blurry, row.retakeReason)
            assertTrue(row.canKeep && !row.canRetry)
            assertTrue(File(row.imagePath).exists())

            enqueue(replaces = old)

            assertTrue(snapshot().failed.isEmpty())
            assertEquals(1, snapshot().processingCount)
        }

    @Test
    fun deletingARetakenPhotoDoesNotBringTheOlderOneBack() =
        runBlocking {
            val old = retake(RetakeReason.Blurry)
            val newer = enqueue(replaces = old)
            checkNotNull(queue.claimNext())
            queue.markRetake(newer, RetakeReason.Glare)

            gateway.discardPhoto(newer)

            assertTrue(snapshot().failed.isEmpty())
            assertThrows(PhotoActionRejectedException::class.java) { runBlocking { gateway.discardPhoto(newer) } }
            Unit
        }

    @Test
    fun forceKeepMovesThePhotoToProcessingThenToALowQualityDraft() =
        runBlocking {
            val id = retake(RetakeReason.Blurry)

            gateway.keepAnyway(id)

            assertTrue(snapshot().failed.isEmpty())
            assertEquals(1, snapshot().processingCount)
            assertThrows(PhotoActionRejectedException::class.java) { runBlocking { gateway.keepAnyway(id) } }
            process()
            assertTrue(snapshot().drafts.single().lowQuality)
            assertEquals(0, snapshot().processingCount)
        }

    @Test
    fun failedPhotoCanBeRetriedOrDiscarded() =
        runBlocking {
            val id = enqueue()
            var state: PhotoState? = null
            while (state != PhotoState.FAILED) {
                checkNotNull(queue.claimNext())
                state = queue.fail(id)
            }
            val row = snapshot().failed.single()
            assertTrue(row.canRetry && !row.canKeep)

            gateway.retryPhoto(id)
            assertTrue(snapshot().failed.isEmpty())
            assertThrows(PhotoActionRejectedException::class.java) { runBlocking { gateway.retryPhoto(id) } }

            gateway.discardPhoto(id)
            assertEquals(0, snapshot().processingCount)
            assertFalse(File(row.imagePath).exists())
        }

    @Test
    fun duplicatePairCountsTheTwinsReviewsAndFollowsDecisions() =
        runBlocking {
            val twin = addDraft()
            data.questions.save(listOf(twin))
            data.reviews.answer(twin, solved = true, ReviewSource.CARD)
            data.reviews.answer(twin, solved = false, ReviewSource.CARD)
            val draft = addDraft()
            assertNull(gateway.observeDuplicate(draft).first())
            data.questions.markDuplicate(draft, twin)

            assertEquals(twin, snapshot().drafts.single().duplicateOf)
            val pair = checkNotNull(gateway.observeDuplicate(draft).first())
            assertEquals(LocalDate.of(2026, 12, 26), pair.existingAddedOn)
            assertEquals("Üslü İfadeler", pair.topicName)
            assertEquals(2 to 1, pair.reviewCount to pair.failedCount)
            assertTrue(File(pair.newImagePath).exists() && File(pair.existingImagePath).exists())

            gateway.keepBoth(draft)

            assertNull(snapshot().drafts.single().duplicateOf)
            assertNull(gateway.observeDuplicate(draft).first())
        }

    @Test
    fun addingAnywayKeepsBothOnlyForTheWarnedDraft() =
        runBlocking {
            val twin = addDraft()
            data.questions.save(listOf(twin))
            val warned = addDraft()
            val plain = addDraft()
            data.questions.markDuplicate(warned, twin)

            gateway.saveAll(listOf(warned, plain), keepDuplicates = true)

            assertEquals(DuplicateDecision.KEEP_BOTH, data.questions.get(warned)?.duplicateDecision)
            assertNull(data.questions.get(plain)?.duplicateDecision)
            assertEquals(QuestionStatus.SAVED, data.questions.get(warned)?.status)
            assertNull(gateway.observeSavedDuplicate(warned).first())
        }

    @Test
    fun deletedTwinClearsTheDuplicateAndDiscardRemovesTheNewDraft() =
        runBlocking {
            val twin = addDraft()
            data.questions.save(listOf(twin))
            val draft = addDraft()
            data.questions.markDuplicate(draft, twin)

            data.questions.delete(listOf(twin))

            assertNull(gateway.observeDuplicate(draft).first())
            assertNull(snapshot().drafts.single().duplicateOf)
            gateway.discardDraft(draft)
            assertTrue(snapshot().drafts.isEmpty())
            assertNull(gateway.observeDuplicate(draft).first())
        }

    @Test
    fun cancellingDuringDiscardStillRemovesTheWholeRetakeChain() =
        runBlocking {
            val old = retake(RetakeReason.Blurry)
            val newer = enqueue(replaces = old)
            checkNotNull(queue.claimNext())
            queue.markRetake(newer, RetakeReason.Glare)
            lateinit var job: Job
            val cancelling =
                object : PhotoQueueRepository by queue {
                    override suspend fun discard(photoId: String): Boolean = queue.discard(photoId).also { job.cancel() }

                    override fun observeProblems() =
                        flow {
                            currentCoroutineContext().ensureActive()
                            emitAll(queue.observeProblems())
                        }
                }

            job = launch(start = CoroutineStart.LAZY) { gateway(cancelling).discardPhoto(newer) }
            job.join()

            assertTrue(job.isCancelled)
            assertTrue(queue.observeProblems().first().isEmpty())
            assertTrue(snapshot().failed.isEmpty())
        }

    @Test
    fun cancellingDoesNotSplitRequeueFromStartingTheWork() =
        runBlocking {
            val started = mutableListOf<String>()
            lateinit var job: Job
            val slow =
                object : PhotoResubmit {
                    override suspend fun forceKeep(photoId: String) = requeue("keep")

                    override suspend fun retry(photoId: String) = requeue("retry")

                    private suspend fun requeue(name: String): Boolean {
                        job.cancel()
                        yield()
                        started += name
                        return true
                    }
                }
            val target = gateway(resubmit = slow)

            job = launch(start = CoroutineStart.LAZY) { target.keepAnyway("a") }
            job.join()
            job = launch(start = CoroutineStart.LAZY) { target.retryPhoto("b") }
            job.join()

            assertEquals(listOf("keep", "retry"), started)
        }
}
