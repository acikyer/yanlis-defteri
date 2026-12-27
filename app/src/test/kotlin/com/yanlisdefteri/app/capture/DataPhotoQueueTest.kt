package com.yanlisdefteri.app.capture

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.yanlisdefteri.app.testing.StoredNotebook
import com.yanlisdefteri.app.testing.await
import com.yanlisdefteri.core.edit.EditRecipe
import com.yanlisdefteri.core.model.RetakeReason
import com.yanlisdefteri.core.model.Subject
import com.yanlisdefteri.data.db.PhotoSource
import com.yanlisdefteri.data.db.ProcessingStep
import com.yanlisdefteri.data.db.TagState
import com.yanlisdefteri.data.files.StoreFolder
import com.yanlisdefteri.data.question.Change
import com.yanlisdefteri.data.question.NewQuestion
import com.yanlisdefteri.data.question.QuestionImage
import com.yanlisdefteri.data.question.QuestionPatch
import com.yanlisdefteri.data.queue.NewPhoto
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Test
import org.junit.runner.RunWith
import java.io.IOException
import java.time.Instant

@RunWith(AndroidJUnit4::class)
class DataPhotoQueueTest {
    private val stored = StoredNotebook()
    private val data = stored.data
    private val queue = DataPhotoQueue(data, flowOf(null)) { data.photoQueue.retry(it) }

    private fun items(condition: (List<QueueItem>) -> Boolean) = queue.items.await(condition)

    private fun pending(condition: (List<QueueItem>) -> Boolean) = queue.labelPending.await(condition)

    private fun file(folder: StoreFolder) = data.files.write(folder, "jpg") { it.write(1) }

    private fun question(
        tagState: TagState,
        saved: Boolean = true,
    ): NewQuestion {
        val image =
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
                contentHash = byteArrayOf(1),
            )
        return NewQuestion(image, tagState = tagState, saved = saved)
    }

    private suspend fun finish(vararg states: TagState): Pair<String, List<String>> {
        val photo = checkNotNull(data.photoQueue.claimNext())
        return photo.id to data.photoQueue.complete(photo.id, states.map(::question))
    }

    @Test
    fun noBatchGivesAnEmptyList() {
        assertEquals(emptyList<QueueItem>(), items { true })
        assertEquals(emptyList<QueueItem>(), pending { true })
    }

    @Test
    fun everyStoredStateMapsToItsQueueStatus() =
        runBlocking<Unit> {
            val ids = stored.enqueue(6)
            finish(TagState.DONE)
            val (_, questions) = finish(TagState.DONE, TagState.PENDING, TagState.PENDING)
            data.photoQueue.markRetake(checkNotNull(data.photoQueue.claimNext()).id, RetakeReason.Blurry)
            repeat(3) {
                assertEquals(ids[3], checkNotNull(data.photoQueue.claimNext()).id)
                data.photoQueue.fail(ids[3])
            }
            data.photoQueue.claimNext()

            val items = items { list -> list.getOrNull(4)?.status == QueueStatus.PROCESSING }

            assertEquals(ids, items.map { it.photoId })
            assertEquals(
                listOf(
                    QueueStatus.READY,
                    QueueStatus.LABEL_PENDING,
                    QueueStatus.RETAKE,
                    QueueStatus.FAILED,
                    QueueStatus.PROCESSING,
                    QueueStatus.QUEUED,
                ),
                items.map { it.status },
            )
            assertEquals(listOf(null, questions[1], null, null, null, null), items.map { it.questionId })
            assertEquals(Instant.parse("2026-12-25T09:00:00Z"), items.first().addedAt)
            assertEquals(1L, items.first().image?.length())
        }

    @Test
    fun onlyExactlyMatchingStepsAreShownWhileProcessing() =
        runBlocking<Unit> {
            stored.enqueue(1)
            val id = checkNotNull(data.photoQueue.claimNext()).id
            ProcessingStep.entries.forEach { step ->
                data.photoQueue.updateStep(id, step)
                val expected = QueueStep.entries.firstOrNull { it.name == step.name }

                val item = items { it.single().step == expected }.single()

                assertEquals(QueueStatus.PROCESSING, item.status)
            }
        }

    @Test
    fun replacedPhotoIsHiddenWithinItsBatch() =
        runBlocking<Unit> {
            val (first) = stored.enqueue(2)
            data.photoQueue.markRetake(checkNotNull(data.photoQueue.claimNext()).id, RetakeReason.Blurry)
            val retake =
                data.photoQueue.enqueue(
                    listOf(NewPhoto(file(StoreFolder.ORIGINALS), PhotoSource.CAMERA, replacesPhotoId = first)),
                )

            val items = items { it.size == 2 }

            assertEquals(retake.single(), items.last().photoId)
        }

    @Test
    fun everyPendingQuestionOfEveryBatchIsListed() =
        runBlocking<Unit> {
            stored.enqueue(1)
            val (oldPhoto, oldQuestions) = finish(TagState.PENDING, TagState.PENDING)
            stored.clock.now = stored.clock.now.plusSeconds(60)
            stored.enqueue(1)
            val (newPhoto, newQuestions) = finish(TagState.PENDING)

            val current = items { it.singleOrNull()?.status == QueueStatus.LABEL_PENDING }
            val waiting = pending { it.size == 3 }

            assertEquals(listOf(newPhoto), current.map { it.photoId })
            assertEquals(listOf(oldPhoto, oldPhoto, newPhoto), waiting.map { it.photoId })
            assertEquals(oldQuestions + newQuestions, waiting.map { it.questionId })
            assertEquals(1L, waiting.first().image?.length())
            assertEquals(current.single(), waiting.last())

            data.questions.setTagState(oldQuestions.first(), TagState.DONE)
            assertEquals(oldQuestions.last(), pending { it.first().questionId != oldQuestions.first() }.first().questionId)
            data.questions.setTagState(oldQuestions.last(), TagState.DONE)
            assertEquals(listOf(newPhoto), pending { it.size == 1 }.map { it.photoId })
        }

    @Test
    fun threePendingQuestionsOfOnePhotoCountAsThreeOnBothScreens() =
        runBlocking<Unit> {
            stored.enqueue(1)
            val (_, questions) = finish(TagState.PENDING, TagState.PENDING, TagState.PENDING)

            val waiting = pending { it.size == 3 }

            assertEquals(questions, waiting.map { it.questionId })
        }

    @Test
    fun draftWaitingForLabelsIsReadyUntilItIsSaved() =
        runBlocking<Unit> {
            stored.enqueue(1)
            val photo = checkNotNull(data.photoQueue.claimNext())
            val (saved, draft) =
                data.photoQueue.complete(
                    photo.id,
                    listOf(question(TagState.PENDING), question(TagState.PENDING, saved = false)),
                )

            assertEquals(QueueStatus.READY, items { it.single().status != QueueStatus.PROCESSING }.single().status)
            assertEquals(listOf(saved), pending { it.isNotEmpty() }.map { it.questionId })

            data.questions.save(listOf(draft))

            items { it.single().status == QueueStatus.LABEL_PENDING }
            assertEquals(listOf(saved, draft), pending { it.size == 2 }.map { it.questionId })
        }

    @Test
    fun lessonIsChosenOnlyWhenSubjectAndTopicAreBothFilled() =
        runBlocking<Unit> {
            stored.enqueue(1)
            val (_, old) = finish(TagState.PENDING)
            stored.clock.now = stored.clock.now.plusSeconds(60)
            stored.enqueue(1)
            val (_, new) = finish(TagState.PENDING)
            val ids = old + new
            assertEquals(listOf(false, false), pending { it.size == 2 }.map { it.lessonChosen })

            ids.forEach { data.questions.update(listOf(it), QuestionPatch(subject = Change(Subject.MATH))) }
            data.questions.update(listOf(ids.first()), QuestionPatch(topicId = Change("konu")))

            val waiting = pending { list -> list.any { it.lessonChosen } }
            assertEquals(listOf(true, false), waiting.map { it.lessonChosen })

            data.questions.update(listOf(ids.last()), QuestionPatch(topicId = Change("konu")))

            pending { list -> list.size == 2 && list.all { it.lessonChosen } }
        }

    private suspend fun failNext() {
        repeat(3) { data.photoQueue.fail(checkNotNull(data.photoQueue.claimNext()).id) }
    }

    @Test
    fun otherProblemsOfAFinishedBatchStayAfterOneIsRetried() =
        runBlocking<Unit> {
            val (first, second) = stored.enqueue(2)
            failNext()
            failNext()
            items { list -> list.size == 2 && list.all { it.status == QueueStatus.FAILED && !it.earlier } }
            stored.clock.now = stored.clock.now.plusSeconds(60)

            queue.retry(first)

            val items = items { list -> list.any { it.earlier } }
            assertEquals(listOf(first, second), items.map { it.photoId })
            assertEquals(listOf(QueueStatus.QUEUED, QueueStatus.FAILED), items.map { it.status })
            assertEquals(listOf(false, true), items.map { it.earlier })
        }

    @Test
    fun earlierRetakeStaysUntilItIsReplaced() =
        runBlocking<Unit> {
            val (old) = stored.enqueue(1)
            data.photoQueue.markRetake(checkNotNull(data.photoQueue.claimNext()).id, RetakeReason.Blurry)
            stored.clock.now = stored.clock.now.plusSeconds(60)
            val (new) = stored.enqueue(1)

            assertEquals(listOf(new, old), items { it.size == 2 }.map { it.photoId })

            val photo = NewPhoto(file(StoreFolder.ORIGINALS), PhotoSource.CAMERA, replacesPhotoId = old)
            val (retake) = data.photoQueue.enqueue(listOf(photo))
            assertEquals(listOf(new, retake), items { list -> list.none { it.photoId == old } }.map { it.photoId })
        }

    @Test
    fun retryRequeuesAFailedPhotoAndReportsWhenItCannot() =
        runBlocking<Unit> {
            val (id) = stored.enqueue(1)
            repeat(3) {
                data.photoQueue.claimNext()
                data.photoQueue.fail(id)
            }
            items { it.single().status == QueueStatus.FAILED }

            queue.retry(id)

            assertNull(items { it.single().status == QueueStatus.QUEUED }.single().step)
            assertThrows(IOException::class.java) { runBlocking { queue.retry(id) } }
        }
}
