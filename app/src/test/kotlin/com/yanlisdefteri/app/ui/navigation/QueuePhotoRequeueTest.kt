package com.yanlisdefteri.app.ui.navigation

import com.yanlisdefteri.app.processing.intake.HookedIntake
import com.yanlisdefteri.app.processing.intake.ImportService
import com.yanlisdefteri.app.processing.work.WorkTestEnvironment
import com.yanlisdefteri.core.edit.NormRect
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

private val BOX = NormRect(0.1, 0.2, 0.9, 0.4)

@RunWith(RobolectricTestRunner::class)
class QueuePhotoRequeueTest {
    private val environment = WorkTestEnvironment()
    private val harness = environment.harness
    private val intake = HookedIntake(harness.queue)
    private val service =
        ImportService(
            environment.application.contentResolver,
            harness.data.files,
            intake,
            environment.scheduler,
            Dispatchers.Unconfined,
        )
    private val requeue = QueuePhotoRequeue(harness.queue) { service }

    @Test
    fun addedRegionsBecomeANewEntryOfTheSamePhoto() =
        runBlocking<Unit> {
            val photo = harness.photo(harness.add().single())

            requeue.addRegions(photo.id, listOf(BOX), 1)

            val added = intake.enqueued.single().single()
            assertEquals(photo.originalFile, added.originalFile)
            assertEquals(listOf(BOX), added.regions)
            assertEquals(1, added.regionTurns)
        }

    @Test
    fun addingToADeletedPhotoFailsWithoutQueueing() {
        assertThrows(IllegalStateException::class.java) {
            runBlocking { requeue.addRegions("yok", listOf(BOX), 0) }
        }

        assertTrue(intake.enqueued.isEmpty())
    }

    @Test
    fun reprocessKeepsTheDrawnRegions() =
        runBlocking<Unit> {
            val id = harness.add().single()

            assertTrue(requeue.reprocess(id, listOf(BOX), 3))
            assertFalse(requeue.reprocess("yok", listOf(BOX), 3))

            assertEquals(listOf(BOX), harness.photo(id).regions)
            assertEquals(3, harness.photo(id).regionTurns)
        }
}
