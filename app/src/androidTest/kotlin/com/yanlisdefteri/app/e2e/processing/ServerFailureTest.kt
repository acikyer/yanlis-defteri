package com.yanlisdefteri.app.e2e.processing

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.work.WorkInfo
import com.yanlisdefteri.app.processing.work.ProcessingScheduler
import com.yanlisdefteri.app.settings.ConnectionSettings
import com.yanlisdefteri.app.testing.ai.AiMode
import com.yanlisdefteri.app.testing.ai.AiReply
import com.yanlisdefteri.app.testing.ai.FakeAiServer
import com.yanlisdefteri.core.edit.EditRecipe
import com.yanlisdefteri.core.model.Subject
import com.yanlisdefteri.data.db.QuestionStatus
import com.yanlisdefteri.data.db.TagState
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

// Uygulamanın yanıt süresi 90 saniyedir.
private const val LATE_REPLY_MILLIS = 92_000L
private const val NEW_KEY = "yeni-anahtar"

/** Hatalı yanıtlarda fotoğraf kalır ve etiket sonradan gelir; nedenin ekranda yazılmasını ProcessingFlowE2eTest sınar. */
@RunWith(AndroidJUnit4::class)
class ServerFailureTest {
    @get:Rule
    val harness = ProcessingHarness()

    @Test
    fun serverErrorIsRetriedByTheBackgroundWork() =
        runBlocking<Unit> {
            FakeAiServer(fallback = AiReply(AiMode.SERVER_ERROR)).use { server ->
                processWithoutLabels(server)
                harness.await("etiket işinin yeniden deneme için beklemesi") {
                    harness.works(ProcessingScheduler.LABEL_WORK).any {
                        it.state == WorkInfo.State.ENQUEUED && it.runAttemptCount > 0
                    }
                }
                assertPhotoKept()

                server.fallback = AiReply()

                awaitLabels()
            }
        }

    @Test
    fun rejectedKeyWaitsUntilTheUserSavesANewOne() =
        runBlocking<Unit> {
            FakeAiServer(fallback = AiReply(AiMode.UNAUTHORIZED)).use { server ->
                processWithoutLabels(server)
                awaitFinishedLabelWork(server)
                assertPhotoKept()
                assertEquals(TagState.PENDING, harness.questions().single().tagState)

                server.fallback = AiReply()
                val saved = ConnectionSettings(server.baseUrl, apiKey = NEW_KEY, model = FakeAiServer.MODEL)
                harness.application.container.settingsDependencies.connectionStore
                    .save(saved)

                awaitLabels()
                assertEquals("Bearer $NEW_KEY", server.requests.last().authorization)
            }
        }

    @Test
    fun brokenJsonIsRetriedWhenTheAppOpensAgain() =
        runBlocking<Unit> {
            FakeAiServer(fallback = AiReply(AiMode.MALFORMED)).use { server ->
                processWithoutLabels(server)
                awaitFinishedLabelWork(server)
                assertPhotoKept()
                assertEquals(TagState.PENDING, harness.questions().single().tagState)

                server.fallback = AiReply()
                harness.processing.scheduler.resume()

                awaitLabels()
            }
        }

    @Test
    fun lateAnswerTimesOutAndTheLabelComesAfterwards() =
        runBlocking<Unit> {
            FakeAiServer().use { server ->
                server.enqueue(AiReply(AiMode.DELAYED, delayMillis = LATE_REPLY_MILLIS))

                processWithoutLabels(server)

                awaitLabels()
                assertPhotoKept()
            }
        }

    // Ekranı olmayan kısım: sınır dışı sayı kırpılır (CommandValidator), geri kalanı atılır.
    @Test
    fun outOfRangeCommandsAndUnknownTopicAreNotTaken() =
        runBlocking<Unit> {
            val wild = AiReply(AiMode.OUT_OF_RANGE)
            FakeAiServer(fallback = wild, checkFallback = wild).use { server ->
                harness.connect(server)

                harness.process(harness.pages.question())

                val question = harness.questions().single()
                val standard = EditRecipe()
                assertEquals(0, question.recipe.quarterTurns)
                assertEquals(standard.fineRotation, question.recipe.fineRotation, 0.0)
                assertNull(question.recipe.corners)
                assertEquals(standard.contrast, question.recipe.contrast)
                assertEquals(100, question.recipe.shadow)
                assertEquals(100, question.recipe.sharpness)
                assertEquals(Subject.MATH, question.subject)
                assertNull(question.topicId)
                assertNull(question.kind)
                assertNull(question.difficulty)
                assertNull(question.questionNo)
                assertEquals(2, server.requests.size)
            }
        }

    /** Analiz başarısız olunca soru taslakta beklemez, etiketsiz olarak deftere geçer. */
    private suspend fun processWithoutLabels(server: FakeAiServer) {
        harness.connect(server)
        harness.process(harness.pages.question())
        assertEquals(QuestionStatus.SAVED, harness.questions().single().status)
    }

    private suspend fun assertPhotoKept() {
        val photo = harness.photos().single()
        assertTrue(
            harness.data.files
                .file(photo.originalFile)
                .length() > 0,
        )
        assertTrue(
            harness.data.files
                .file(harness.questions().single().imageFile)
                .length() > 0,
        )
    }

    private suspend fun awaitFinishedLabelWork(server: FakeAiServer) {
        harness.await("ilk etiket denemesinin bitmesi") {
            val works = harness.works(ProcessingScheduler.LABEL_WORK)
            server.requests.size > 1 && works.isNotEmpty() && works.all { it.state.isFinished }
        }
    }

    private suspend fun awaitLabels() {
        harness.await("etiketin gelmesi") { harness.questions().single().tagState == TagState.DONE }
        assertEquals("mat.ucgenler", harness.questions().single().topicId)
    }
}
