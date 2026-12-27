package com.yanlisdefteri.app.processing.intake

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.yanlisdefteri.app.processing.VisionOutcome
import com.yanlisdefteri.app.processing.work.ProcessingScheduler
import com.yanlisdefteri.app.processing.work.ProcessingScheduler.Companion.PROCESSING_WORK
import com.yanlisdefteri.app.processing.work.WorkTestEnvironment
import com.yanlisdefteri.core.edit.NormRect
import com.yanlisdefteri.core.model.Subject
import com.yanlisdefteri.data.db.PhotoState
import com.yanlisdefteri.data.queue.NewPhoto
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class AddRegionsTest {
    private val environment = WorkTestEnvironment()
    private val harness = environment.harness
    private val resolver = environment.application.contentResolver
    private val intake = HookedIntake(harness.queue)
    private val service =
        ImportService(resolver, harness.data.files, intake, environment.scheduler, Dispatchers.Unconfined)

    private fun startedRuns(): Int = environment.works(PROCESSING_WORK).size

    @Test
    fun addedRegionsBecomeANewRecordOfTheSameImage() =
        runBlocking<Unit> {
            environment.vision.fallback = VisionOutcome.NotConfigured
            val id = harness.add(subject = Subject.MATH).single()
            harness.run()
            val original = harness.photo(id)
            val question = harness.questions().single()
            val regions = listOf(NormRect(0.0, 0.5, 1.0, 0.9))

            val added = service.addRegions(original, regions)

            val queued = intake.enqueued.last().single()
            assertEquals(
                NewPhoto(original.originalFile, original.source, subjectHint = Subject.MATH, regions = regions),
                queued,
            )
            assertEquals(1, startedRuns())
            environment.awaitWorks(PROCESSING_WORK) { works -> works.all { it.state.isFinished } }
            val photo = harness.photo(added)
            assertEquals(PhotoState.DONE, photo.state)
            assertEquals(regions, photo.regions)
            val kept =
                harness.data.questions
                    .observeBatch(original.batchId)
                    .first()
                    .single { it.photoId == id }
            assertEquals(question, kept)
        }

    @Test
    fun emptyRegionListIsRejected() =
        runBlocking<Unit> {
            val id = harness.add().single()
            val photo = harness.photo(id)

            assertThrows(IllegalArgumentException::class.java) {
                runBlocking { service.addRegions(photo, emptyList()) }
            }

            assertTrue(intake.enqueued.isEmpty())
            assertEquals(0, startedRuns())
        }

    @Test
    fun failedRegionEnqueueKeepsTheSharedImage() =
        runBlocking<Unit> {
            val photo = harness.photo(harness.add().single())
            intake.onEnqueue = { throw IllegalStateException("veritabanı") }

            assertThrows(IllegalStateException::class.java) {
                runBlocking { service.addRegions(photo, listOf(NormRect(0.0, 0.0, 1.0, 0.5))) }
            }

            assertTrue(
                harness.data.files
                    .file(photo.originalFile)
                    .exists(),
            )
            assertEquals(0, startedRuns())
        }

    @Test
    fun cancellationAfterRegionEnqueueStartedStillReturnsTheId() =
        runBlocking<Unit> {
            val photo = harness.photo(harness.add().single())
            val service = ImportService(resolver, harness.data.files, intake, environment.scheduler, Dispatchers.IO)
            val entered = CompletableDeferred<Unit>()
            val gate = CompletableDeferred<Unit>()
            intake.onEnqueue = {
                entered.complete(Unit)
                gate.await()
            }
            var added: String? = null
            val job = launch { added = service.addRegions(photo, listOf(NormRect(0.0, 0.0, 1.0, 0.5))) }
            entered.await()

            job.cancel()
            gate.complete(Unit)
            job.join()

            assertEquals(harness.photo(checkNotNull(added)).originalFile, photo.originalFile)
            assertEquals(1, startedRuns())
        }

    @Test
    fun schedulerFailureAfterRegionEnqueueIsNotThrown() =
        runBlocking<Unit> {
            val photo = harness.photo(harness.add().single())
            val scheduler = ProcessingScheduler({ error("WorkManager yok") }, harness.queue, harness.data.questions)
            val service = ImportService(resolver, harness.data.files, intake, scheduler, Dispatchers.Unconfined)

            val added = service.addRegions(photo, listOf(NormRect(0.0, 0.0, 1.0, 0.5)))

            assertEquals(PhotoState.QUEUED, harness.photo(added).state)
        }
}
