package com.yanlisdefteri.app.e2e.processing

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.yanlisdefteri.app.MainActivity
import com.yanlisdefteri.app.R
import com.yanlisdefteri.app.processing.notification.ProcessingNotifications
import com.yanlisdefteri.app.processing.work.ProcessingScheduler
import com.yanlisdefteri.app.testing.ai.AiMode
import com.yanlisdefteri.app.testing.ai.AiReply
import com.yanlisdefteri.app.testing.ai.FakeAiServer
import com.yanlisdefteri.app.testing.system.NotificationShade
import com.yanlisdefteri.data.db.PhotoState
import com.yanlisdefteri.data.files.StoreFolder
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

private const val ACTIVITY_TIMEOUT_MILLIS = 10_000L
private const val TWO_HOURS_MILLIS = 2L * 60 * 60 * 1000
private const val HELD_REPLY_MILLIS = 4_000L

/** Bitiş bildirimi, yetim dosya temizliği ve yedek kapısı. */
@RunWith(AndroidJUnit4::class)
class NotificationAndUpkeepTest {
    @get:Rule
    val harness = ProcessingHarness()

    // Açılan ekranın kendisi ve widget ayrıca sınanacağı için AKIS-34 kodu yazılmaz.
    @Test
    fun tappingTheResultNotificationAsksForTheResultsScreen() =
        runBlocking<Unit> {
            harness.process(harness.pages.question())
            val title = harness.application.resources.getQuantityString(R.plurals.result_ready, 1, 1)
            harness.await("bitiş bildirimi") { harness.resultNotificationTitle() == title }
            val instrumentation = InstrumentationRegistry.getInstrumentation()
            val monitor = instrumentation.addMonitor(MainActivity::class.java.name, null, false)
            try {
                NotificationShade.open()
                NotificationShade.tap(title)

                val activity = instrumentation.waitForMonitorWithTimeout(monitor, ACTIVITY_TIMEOUT_MILLIS)
                assertNotNull("Bildirim ekran açmadı", activity)
                val destination = activity?.intent?.getStringExtra(ProcessingNotifications.EXTRA_DESTINATION)
                activity?.finish()
                assertEquals(ProcessingNotifications.DESTINATION_RESULTS, destination)
            } finally {
                instrumentation.removeMonitor(monitor)
                NotificationShade.close()
            }
        }

    @Test
    fun finishedQueueRemovesOnlyOldUnreferencedFiles() =
        runBlocking<Unit> {
            val first = harness.process(harness.pages.question(0)).single()
            val question = harness.questions().single()
            val referenced =
                listOf(harness.photo(first).originalFile, question.imageFile, question.thumbFile)
                    .map(harness.data.files::file)
            val oldOrphan = orphan()
            val newOrphan = orphan()
            val past = System.currentTimeMillis() - TWO_HOURS_MILLIS
            (referenced + oldOrphan).forEach { assertTrue(it.setLastModified(past)) }

            harness.process(harness.pages.question(1))

            assertFalse(oldOrphan.exists())
            assertTrue(newOrphan.exists())
            referenced.forEach { assertTrue(it.name, it.exists()) }
        }

    @Test
    fun processingStopsWhileTheBackupGateIsHeldAndResumesAfterwards() =
        runBlocking<Unit> {
            FakeAiServer(fallback = AiReply(AiMode.DELAYED, delayMillis = HELD_REPLY_MILLIS)).use { server ->
                harness.connect(server)
                val first = harness.import(listOf(harness.pages.question(0))).single()
                harness.await("analiz isteği") { server.requests.isNotEmpty() }

                val added =
                    harness.processing.gate.whilePaused {
                        server.fallback = AiReply()
                        val second = harness.import(listOf(harness.pages.question(1))).single()
                        harness.await("sıra işinin durması") {
                            harness.works(ProcessingScheduler.PROCESSING_WORK).all { it.state.isFinished }
                        }
                        assertEquals(List(2) { PhotoState.QUEUED }, harness.photos().map { it.state })
                        // Durdurulan deneme fotoğrafın hakkından düşmez.
                        assertEquals(0, harness.photo(first).attempts)
                        assertEquals(1, server.requests.size)
                        assertEquals(emptyList<Any>(), harness.questions())
                        second
                    }

                harness.awaitProcessed(listOf(first, added))
                assertEquals(setOf(first, added), harness.questions().map { it.photoId }.toSet())
                assertEquals(2, harness.questions().size)
            }
        }

    private fun orphan(): File {
        val path = harness.data.files.write(StoreFolder.QUESTIONS, "jpg") { it.write(0) }
        return harness.data.files.file(path)
    }
}
