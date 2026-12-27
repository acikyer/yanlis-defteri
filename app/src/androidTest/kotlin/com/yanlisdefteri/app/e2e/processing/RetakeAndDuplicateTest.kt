package com.yanlisdefteri.app.e2e.processing

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.yanlisdefteri.app.testing.ai.AiReply
import com.yanlisdefteri.app.testing.ai.FakeAiAnswer
import com.yanlisdefteri.app.testing.ai.FakeAiServer
import com.yanlisdefteri.app.testing.samples.SamplePage
import com.yanlisdefteri.core.model.PageEdge
import com.yanlisdefteri.core.model.RetakeReason
import com.yanlisdefteri.data.db.DuplicateDecision
import com.yanlisdefteri.data.db.PhotoState
import com.yanlisdefteri.data.db.QuestionStatus
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Yeniden çekim nedeni, "Yine de kaydet" ve kopya işareti; uyarıların ekranı ayrıca sınanacak. */
@RunWith(AndroidJUnit4::class)
class RetakeAndDuplicateTest {
    @get:Rule
    val harness = ProcessingHarness()

    @Test
    fun blurredPhotoNamesTheReasonAndForceKeepMarksLowQuality() =
        runBlocking<Unit> {
            FakeAiServer().use { server ->
                harness.connect(server)

                val id = harness.process(harness.pages.unreadablyBlurred()).single()

                val photo = harness.photo(id)
                assertEquals(PhotoState.RETAKE, photo.state)
                assertEquals(RetakeReason.Blurry.code, photo.retakeCode)
                assertEquals(emptyList<Any>(), harness.questions())
                // Telefondaki ölçüm yeter; fotoğraf dışarı gönderilmez.
                assertEquals(0, server.requests.size)

                keepAnyway(id)
            }
        }

    @Test
    fun cutPhotoNamesTheEdgeAndForceKeepMarksLowQuality() =
        runBlocking<Unit> {
            val question = FakeAiAnswer.Question(complete = false, missing = "sağ taraf")
            val answer = FakeAiAnswer.build(listOf(question), retakeReason = "kenar_kesik", cutEdge = "sag")
            FakeAiServer(fallback = AiReply(answer = answer)).use { server ->
                harness.connect(server)

                val id = harness.process(harness.pages.sample(SamplePage.CUT_RIGHT)).single()

                val photo = harness.photo(id)
                assertEquals(PhotoState.RETAKE, photo.state)
                assertEquals("edge", photo.retakeCode)
                assertEquals(PageEdge.RIGHT, photo.retakeEdge)
                assertEquals(emptyList<Any>(), harness.questions())

                keepAnyway(id)
            }
        }

    @Test
    fun samePhotoAgainIsMarkedAsCopyOfTheSavedQuestion() =
        runBlocking<Unit> {
            harness.process(harness.pages.sample(SamplePage.CLEAN))
            val original = harness.questions().single()
            harness.data.questions.save(listOf(original.id))
            harness.process(harness.pages.question(1))
            val other = harness.questions().single { it.id != original.id }
            assertNull(other.duplicateOfId)

            val copyPhoto = harness.process(harness.pages.sample(SamplePage.DUPLICATE)).single()

            val copy = harness.questions().single { it.photoId == copyPhoto }
            assertEquals(original.id, copy.duplicateOfId)
            harness.data.questions.keepBoth(copy.id)
            assertEquals(DuplicateDecision.KEEP_BOTH, harness.questions().single { it.id == copy.id }.duplicateDecision)
            assertEquals(3, harness.questions().size)
        }

    @Test
    fun twoCopiesInOneSelectionMarkOnlyTheLaterDraft() =
        runBlocking<Unit> {
            val (firstPhoto, secondPhoto) =
                harness.process(harness.pages.sample(SamplePage.CLEAN), harness.pages.sample(SamplePage.DUPLICATE))

            val questions = harness.questions()
            val first = questions.single { it.photoId == firstPhoto }
            val second = questions.single { it.photoId == secondPhoto }
            assertEquals(QuestionStatus.DRAFT, first.status)
            assertEquals(QuestionStatus.DRAFT, second.status)
            assertNull(first.duplicateOfId)
            assertEquals(first.id, second.duplicateOfId)
        }

    private suspend fun keepAnyway(photoId: String) {
        assertTrue(harness.processing.importService.forceKeep(photoId))
        harness.awaitProcessed(listOf(photoId))

        assertEquals(PhotoState.DONE, harness.photo(photoId).state)
        assertTrue(harness.questions().single { it.photoId == photoId }.lowQuality)
    }
}
