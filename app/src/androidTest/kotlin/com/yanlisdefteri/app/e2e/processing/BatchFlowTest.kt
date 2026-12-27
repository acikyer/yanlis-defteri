package com.yanlisdefteri.app.e2e.processing

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.yanlisdefteri.app.R
import com.yanlisdefteri.app.testing.Covers
import com.yanlisdefteri.app.testing.ai.AiMode
import com.yanlisdefteri.app.testing.ai.AiReply
import com.yanlisdefteri.app.testing.ai.FakeAiAnswer
import com.yanlisdefteri.app.testing.ai.FakeAiServer
import com.yanlisdefteri.app.testing.samples.SamplePage
import com.yanlisdefteri.core.model.Subject
import com.yanlisdefteri.data.db.PhotoState
import com.yanlisdefteri.data.db.QuestionStatus
import com.yanlisdefteri.data.db.TagState
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

private const val FIRST_SELECTION = 20
private const val ADDED_LATER = 2
private const val ANALYSIS_DELAY_MILLIS = 500L
private const val LONG_BATCH_MILLIS = 600_000L

private data class Label(
    val subject: Subject,
    val topic: String,
    val topicId: String,
)

private val labels =
    listOf(
        Label(Subject.MATH, "Üçgenler", "mat.ucgenler"),
        Label(Subject.MATH, "Basit Olayların Olma Olasılığı", "mat.basit-olaylarin-olma-olasiligi"),
        Label(Subject.SCIENCE, "Basınç", "fen.basinc"),
    )

private fun question(
    label: Label,
    number: Int,
    box: List<Int> = listOf(20, 20, 980, 500),
) = FakeAiAnswer.Question(number = number, box = box, subject = label.subject.displayName, topic = label.topic)

/** Seçilen fotoğraflardan deftere kadar. */
@RunWith(AndroidJUnit4::class)
class BatchFlowTest {
    @get:Rule
    val harness = ProcessingHarness()

    // Ekranlar (seçim, kontrol) henüz bağlanmadığı için AKIS-03 kodu yazılmaz.
    @Test
    fun threePhotosReachTheNotebookWithTheirSubjectAndTopic() =
        runBlocking<Unit> {
            FakeAiServer().use { server ->
                harness.connect(server)
                val answers = labels.mapIndexed { i, label -> FakeAiAnswer.build(listOf(question(label, i + 1))) }
                server.enqueue(*answers.map { AiReply(answer = it) }.toTypedArray())

                val ids = harness.process(*Array(labels.size) { harness.pages.question(it) })
                harness.data.questions.save(harness.questions().map { it.id })

                val saved =
                    harness.data.questions
                        .observeByStatus(QuestionStatus.SAVED)
                        .first()
                val found = saved.associate { it.photoId to (it.subject to it.topicId) }
                assertEquals(ids.zip(labels.map { it.subject to it.topicId }).toMap(), found)
                val entries =
                    harness.data.questions
                        .observeEntries()
                        .first()
                assertEquals(saved.map { it.id }.toSet(), entries.map { it.id }.toSet())
            }
        }

    @Test
    @Covers("AKIS-04")
    fun photosAddedWhileRunningFinishLastWithOneNotification() =
        runBlocking<Unit> {
            FakeAiServer(fallback = AiReply(AiMode.DELAYED, delayMillis = ANALYSIS_DELAY_MILLIS)).use { server ->
                harness.connect(server)
                val total = FIRST_SELECTION + ADDED_LATER
                val first = harness.import(List(FIRST_SELECTION) { harness.pages.question(it) })
                harness.await("ilk fotoğrafın bitmesi") { harness.photos().any { it.state == PhotoState.DONE } }

                val added = harness.import(List(ADDED_LATER) { harness.pages.question(it) })
                val running =
                    checkNotNull(
                        harness.data.photoQueue
                            .observeCurrent()
                            .first(),
                    )
                assertTrue("İş ekleme sırasında bitmiş", running.finishedAt == null && running.finished < FIRST_SELECTION)
                assertEquals(total, running.total)

                var announcedEarly = false
                harness.await("22 fotoğrafın bitmesi", LONG_BATCH_MILLIS) {
                    val announced = harness.resultNotificationTitle() != null
                    val finished =
                        harness.data.photoQueue
                            .observeCurrent()
                            .first()
                            ?.finishedAt != null
                    announcedEarly = announcedEarly || (announced && !finished)
                    finished
                }
                harness.awaitProcessed(first + added)
                assertFalse("Bildirim parti bitmeden geldi", announcedEarly)

                assertEquals(first + added, harness.photos().map { it.id })
                assertEquals(List(total) { PhotoState.DONE }, harness.photos().map { it.state })
                assertEquals(first + added, harness.questions().sortedBy { it.createdAt }.map { it.photoId })
                assertEquals(emptyList<Any>(), harness.data.photoQueue.unnotified())
                // Başlık bütün partiyi sayar; ikiye bölünmüş bildirim daha küçük bir sayı gösterirdi.
                val title = harness.application.resources.getQuantityString(R.plurals.result_ready, total, total)
                harness.await("bitiş bildirimi") { harness.resultNotificationTitle() == title }
            }
        }

    @Test
    @Covers("AKIS-06")
    fun threeQuestionsOnOnePageAreLabelledSeparately() =
        runBlocking<Unit> {
            FakeAiServer().use { server ->
                harness.connect(server)
                val boxes = listOf(listOf(20, 40, 800, 335), listOf(20, 350, 800, 645), listOf(20, 660, 820, 890))
                val answer = FakeAiAnswer.build(labels.mapIndexed { i, label -> question(label, i + 1, boxes[i]) })
                server.enqueue(AiReply(answer = answer))

                val id = harness.process(harness.pages.sample(SamplePage.THREE_QUESTIONS)).single()

                val questions = harness.questions().sortedBy { it.questionNo }
                assertEquals(listOf(1, 2, 3), questions.map { it.questionNo })
                assertEquals(List(3) { id }, questions.map { it.photoId })
                assertEquals(List(3) { TagState.DONE }, questions.map { it.tagState })
                assertEquals(labels.map { it.subject }, questions.map { it.subject })
                assertEquals(labels.map { it.topicId }, questions.map { it.topicId })
                assertEquals(3, questions.map { it.imageFile }.toSet().size)
                val tops = questions.map { checkNotNull(it.recipe.crop).top }
                assertEquals(tops.sorted().distinct(), tops)
            }
        }
}
