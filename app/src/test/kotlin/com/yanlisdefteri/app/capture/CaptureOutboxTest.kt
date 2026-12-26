package com.yanlisdefteri.app.capture

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.yanlisdefteri.app.testing.FakeIntake
import com.yanlisdefteri.data.db.PhotoSource
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import java.io.File
import java.io.IOException
import java.util.UUID

private const val HOUR_MS = 3_600_000L

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(AndroidJUnit4::class)
class CaptureOutboxTest {
    @get:Rule
    val folder = TemporaryFolder()

    private val dispatcher = UnconfinedTestDispatcher()
    private val intake = FakeIntake()
    private val directory by lazy { File(folder.root, "queue") }

    // Aynı klasörle kurulan yeni örnek, süreç ölüp yeniden açılmış gibidir.
    private fun outbox() = CaptureOutbox(directory, intake, CoroutineScope(SupervisorJob() + dispatcher), dispatcher, dispatcher)

    private fun CaptureOutbox.shoot(
        content: String,
        replaces: String? = null,
    ) {
        val shot = requireNotNull(open(replaces))
        shot.file.writeText(content)
        assertTrue(commit(shot))
    }

    private fun files(): List<File> = directory.listFiles().orEmpty().sortedBy { it.name }

    @Test
    fun successDeletesTheFile() {
        val outbox = outbox()

        outbox.shoot("a")

        assertEquals(listOf("a"), intake.calls.map { it.bytes })
        assertNotNull(intake.calls.single().requestKey)
        assertEquals(PhotoSource.CAMERA, intake.calls.single().source)
        assertTrue(files().isEmpty())
        assertTrue(
            outbox.state.value.failed
                .isEmpty(),
        )
        assertEquals(1, outbox.state.value.added.size)
    }

    @Test
    fun failureKeepsTheFileAndPublishesIt() {
        intake.failure = IOException("disk")
        val outbox = outbox()

        outbox.shoot("a", replaces = "4")

        val failed =
            outbox.state.value.failed
                .single()
        assertEquals(IntakeFailure.STORAGE to "4", failed.failure to failed.replacesPhotoId)
        assertEquals("a", files().single().readText())
    }

    @Test
    fun unreadableAndDatabaseErrorsAreTold() {
        intake.unreadable = 1
        val outbox = outbox()
        outbox.shoot("a")
        intake.unreadable = 0
        intake.failure = IllegalStateException("db")
        outbox.shoot("b")

        assertEquals(
            listOf(IntakeFailure.UNREADABLE, IntakeFailure.ADD),
            outbox.state.value.failed
                .map { it.failure },
        )
    }

    @Test
    fun oneConsumerAddsInShootingOrder() {
        val gate = CompletableDeferred<Unit>()
        intake.gate = gate
        val outbox = outbox()

        outbox.shoot("a")
        outbox.shoot("b")

        assertEquals(listOf("a"), intake.calls.map { it.bytes })
        gate.complete(Unit)
        assertEquals(listOf("a", "b"), intake.calls.map { it.bytes })
    }

    @Test
    fun failedShotsSurviveProcessDeathWithOrderKeyAndReplacedId() {
        intake.failure = IOException("disk")
        val first = outbox()
        first.shoot("a", replaces = "9")
        first.shoot("b")
        val keys = intake.calls.map { it.requestKey }
        intake.calls.clear()
        intake.failure = null

        outbox().resume()

        assertEquals(listOf("a", "b"), intake.calls.map { it.bytes })
        assertEquals(keys, intake.calls.map { it.requestKey })
        assertEquals(listOf("9", null), intake.calls.map { it.replacesPhotoId })
        assertTrue(files().isEmpty())
    }

    @Test
    fun newShotsAfterARestartQueueBehindTheOldOnes() {
        intake.failure = IOException("disk")
        outbox().shoot("eski")
        intake.failure = IOException("disk")
        val outbox = outbox()
        outbox.shoot("yeni")
        intake.failure = null
        intake.calls.clear()

        outbox.resume()

        assertEquals(listOf("eski", "yeni"), intake.calls.map { it.bytes })
    }

    @Test
    fun resumeDoesNotTakeTheRunningShotTwice() {
        val gate = CompletableDeferred<Unit>()
        intake.gate = gate
        val outbox = outbox()
        outbox.shoot("a")

        outbox.resume()
        outbox.resume()
        gate.complete(Unit)

        assertEquals(1, intake.calls.size)
    }

    @Test
    fun halfWrittenShotIsNeverQueuedAndOldOnesAreRemoved() {
        val dying = outbox()
        val half = requireNotNull(dying.open(null)).file
        half.writeText("yarım")

        outbox().resume()
        assertTrue(intake.calls.isEmpty())
        assertTrue(half.exists())

        half.setLastModified(System.currentTimeMillis() - HOUR_MS)
        outbox().resume()

        assertTrue(intake.calls.isEmpty())
        assertFalse(half.exists())
    }

    @Test
    fun resumeKeepsTheShotBeingTakenHoweverOld() {
        val outbox = outbox()
        val shot = requireNotNull(outbox.open(null))
        shot.file.writeText("a")
        shot.file.setLastModified(System.currentTimeMillis() - HOUR_MS)

        outbox.resume()

        assertTrue(shot.file.exists())
    }

    @Test
    fun abandonedShotLeavesNothing() {
        val outbox = outbox()
        val shot = requireNotNull(outbox.open(null))
        shot.file.writeText("a")

        outbox.abandon(shot)

        assertTrue(files().isEmpty())
    }

    @Test
    fun retryAndDiscardActOnFailedShots() {
        intake.failure = IOException("disk")
        val outbox = outbox()
        outbox.shoot("a")
        val before =
            outbox.state.value.failed
                .single()

        outbox.retry()
        val again =
            outbox.state.value.failed
                .single()
        assertEquals(before.id, again.id)
        assertTrue(again.attempt > before.attempt)

        outbox.discard(listOf(again.id))

        assertTrue(files().isEmpty())
        assertTrue(
            outbox.state.value.failed
                .isEmpty(),
        )
        outbox.resume()
        assertEquals(2, intake.calls.size)
    }

    @Test
    fun aNewRetakeShotDropsTheOlderOneForTheSamePhoto() {
        intake.failure = IOException("disk")
        val outbox = outbox()
        outbox.shoot("eski", replaces = "3")
        outbox.shoot("baska", replaces = null)
        intake.failure = null
        intake.calls.clear()

        outbox.shoot("yeni", replaces = "3")

        assertEquals(listOf("yeni"), intake.calls.map { it.bytes })
        assertEquals(listOf("baska"), files().map { it.readText() })
    }

    @Test
    fun unusableFolderGivesNoShot() {
        val unusable = File(folder.newFile("dolu"), "queue")
        val outbox = CaptureOutbox(unusable, intake, CoroutineScope(dispatcher), dispatcher, dispatcher)

        assertEquals(null, outbox.open(null))
    }

    @Test
    fun uuidIdSurvivesProcessDeath() {
        val id = "3f2b9c1e-7a44-4d0b-9f6e-0c1a2b3d4e5f"
        intake.failure = IOException("disk")
        outbox().shoot("a", replaces = id)
        intake.calls.clear()
        intake.failure = null

        outbox().resume()

        assertEquals(listOf(id), intake.calls.map { it.replacesPhotoId })
        assertTrue(files().isEmpty())
    }

    @Test
    fun idThatDoesNotFitAFileNameGivesNoShot() {
        val outbox = outbox()

        listOf("", "x", "a/b", "..", "a_b", "a b", "a".repeat(65)).forEach { assertEquals(it, null, outbox.open(it)) }
        assertTrue(files().isEmpty())
    }

    @Test
    fun aRunningOldRetakeThatFailsNeverComesBackOverTheNewOne() {
        val first = CompletableDeferred<Unit>()
        intake.gate = first
        val outbox = outbox()
        outbox.shoot("old", replaces = "4")
        outbox.shoot("new", replaces = "4")
        intake.failure = IOException("disk")
        val second = CompletableDeferred<Unit>()
        intake.gate = second
        first.complete(Unit)
        intake.failure = null
        second.complete(Unit)
        outbox.resume()

        assertEquals(listOf("old", "new"), intake.calls.map { it.bytes })
        assertTrue(
            outbox.state.value.failed
                .isEmpty(),
        )
        assertTrue(files().isEmpty())
    }

    // Sıra: önce yeni çekim kalıcı adını alır, sonra eskisi beklemeden silinir; arada ölünürse tarama yeniyi tutar.
    @Test
    fun olderFileIsGoneAsSoonAsTheNewRetakeIsCommitted() {
        intake.failure = IOException("disk")
        // Arka plan işleri hiç koşmaz: süreç commit'ten hemen sonra ölmüş gibidir.
        val outbox =
            CaptureOutbox(directory, intake, CoroutineScope(SupervisorJob() + dispatcher), StandardTestDispatcher(), dispatcher)
        outbox.shoot("old", replaces = "4")

        outbox.shoot("new", replaces = "4")

        assertEquals(listOf("new"), files().map { it.readText() })
    }

    @Test
    fun aRetakeAlsoRemovesTheOlderFileLeftByAnEarlierProcess() {
        intake.failure = IOException("disk")
        outbox().shoot("old", replaces = "4")
        intake.failure = null

        outbox().shoot("new", replaces = "4")
        intake.calls.clear()
        outbox().resume()

        assertTrue(intake.calls.isEmpty())
        assertTrue(files().isEmpty())
    }

    @Test
    fun scanKeepsOnlyTheNewestShotOfTheSamePhoto() {
        val old = "0000000001_${UUID.randomUUID()}_4.jpg"
        val new = "0000000002_${UUID.randomUUID()}_4.jpg"
        directory.mkdirs()
        File(directory, old).writeText("old")
        File(directory, new).writeText("new")
        intake.failure = IOException("disk")

        outbox().resume()

        assertEquals(listOf("new"), intake.calls.map { it.bytes })
        assertEquals(listOf(new), files().map { it.name })
    }
}
