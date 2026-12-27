package com.yanlisdefteri.app.e2e.processing

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.yanlisdefteri.app.testing.ai.AiRequestKind
import com.yanlisdefteri.app.testing.ai.FakeAiServer
import com.yanlisdefteri.data.db.PhotoSource
import com.yanlisdefteri.data.db.PhotoState
import com.yanlisdefteri.data.files.StoreFolder
import com.yanlisdefteri.data.queue.NewPhoto
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Test süreci öldürülemediği için ölümden kalan kayıt elle kurulup açılıştaki resume çağrılır; AKIS-05 bu yüzden yazılmaz. */
@RunWith(AndroidJUnit4::class)
class ResumeFlowTest {
    @get:Rule
    val harness = ProcessingHarness()

    @Test
    fun interruptedQueueContinuesWithoutMissingOrDoubleQuestions() =
        runBlocking<Unit> {
            FakeAiServer().use { server ->
                harness.connect(server)
                val done = harness.process(harness.pages.question(0)).single()
                val before = harness.questions().single()
                val waiting = harness.data.photoQueue.enqueue(List(3) { stored(it) })
                val interrupted = checkNotNull(harness.data.photoQueue.claimNext())
                assertEquals(waiting.first(), interrupted.id)

                harness.processing.scheduler.resume()
                harness.awaitProcessed(waiting)

                val questions = harness.questions()
                assertEquals((waiting + done).associateWith { 1 }, questions.groupingBy { it.photoId }.eachCount())
                assertEquals(before.id, questions.single { it.photoId == done }.id)
                assertEquals(List(3) { PhotoState.DONE }, harness.photos().filter { it.id in waiting }.map { it.state })
                // Yarım kalan deneme de sayılır.
                assertEquals(2, harness.photo(interrupted.id).attempts)
                assertEquals(4, server.requests.count { it.kind == AiRequestKind.ANALYSIS })
            }
        }

    /** Alınmış ama işi henüz kurulmamış fotoğraf. */
    private fun stored(index: Int): NewPhoto {
        val source = harness.pages.question(index)
        val path = harness.data.files.write(StoreFolder.ORIGINALS, "jpg") { out -> source.inputStream().use { it.copyTo(out) } }
        return NewPhoto(path, PhotoSource.GALLERY)
    }
}
