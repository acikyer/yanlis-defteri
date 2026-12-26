package com.yanlisdefteri.app.capture

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.yanlisdefteri.app.testing.FakeIntake
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import java.io.File
import java.io.IOException
import kotlin.coroutines.CoroutineContext

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(AndroidJUnit4::class)
class CaptureOutboxRaceTest {
    @get:Rule
    val folder = TemporaryFolder()

    private val intake = FakeIntake()
    private val directory by lazy { File(folder.root, "queue") }

    private fun CaptureOutbox.taken(content: String): PendingShot = requireNotNull(open("4")).also { it.file.writeText(content) }

    @Test
    fun anOlderRetakeCommittedAfterTheNewerOneIsDropped() {
        val dispatcher = UnconfinedTestDispatcher()
        val outbox = CaptureOutbox(directory, intake, CoroutineScope(SupervisorJob() + dispatcher), dispatcher, dispatcher)
        val gate = CompletableDeferred<Unit>()
        intake.gate = gate
        val old = outbox.taken("old")
        val new = outbox.taken("new")

        assertTrue(outbox.commit(new))
        assertTrue(outbox.commit(old))
        gate.complete(Unit)

        assertEquals(listOf("new"), intake.calls.map { it.bytes })
        // Eski çekimi bekleyen ekran kilitli kalmasın.
        assertEquals(setOf(old.id, new.id), outbox.state.value.added)
        assertTrue(directory.listFiles().orEmpty().isEmpty())
    }

    @Test
    fun theDiscardedSetIsOnlyTouchedOffTheIoDispatcher() {
        val main = StandardTestDispatcher()
        var onIo = false
        val io =
            object : CoroutineDispatcher() {
                override fun dispatch(
                    context: CoroutineContext,
                    block: Runnable,
                ) = main.dispatch(
                    context,
                    Runnable {
                        onIo = true
                        try {
                            block.run()
                        } finally {
                            onIo = false
                        }
                    },
                )
            }
        val outbox = CaptureOutbox(directory, intake, CoroutineScope(SupervisorJob() + main), io, main)
        val additions = mutableListOf<Boolean>()
        // Küme dışa kapalıdır; hangi iş parçacığında değiştiği ancak araya girilerek görülür.
        CaptureOutbox::class.java.getDeclaredField("discarded").apply { isAccessible = true }.set(
            outbox,
            object : LinkedHashSet<String>() {
                override fun add(element: String): Boolean {
                    additions.add(onIo)
                    return super.add(element)
                }
            },
        )
        val gate = CompletableDeferred<Unit>()
        intake.gate = gate
        outbox.commit(outbox.taken("old"))
        main.scheduler.runCurrent()
        outbox.commit(outbox.taken("new"))
        intake.failure = IOException("disk")
        intake.gate = null
        gate.complete(Unit)
        main.scheduler.advanceUntilIdle()

        assertEquals(listOf(false), additions)
    }
}
