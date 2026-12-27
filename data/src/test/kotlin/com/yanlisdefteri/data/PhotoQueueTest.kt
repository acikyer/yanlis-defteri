package com.yanlisdefteri.data

import com.yanlisdefteri.core.edit.NormRect
import com.yanlisdefteri.core.model.PageEdge
import com.yanlisdefteri.core.model.RetakeReason
import com.yanlisdefteri.core.model.Subject
import com.yanlisdefteri.data.db.PhotoSource
import com.yanlisdefteri.data.db.PhotoState
import com.yanlisdefteri.data.db.ProcessingStep
import com.yanlisdefteri.data.db.QuestionStatus
import com.yanlisdefteri.data.db.TagState
import com.yanlisdefteri.data.files.StoreFolder
import com.yanlisdefteri.data.question.AiTags
import com.yanlisdefteri.data.question.NewQuestion
import com.yanlisdefteri.data.queue.NewPhoto
import com.yanlisdefteri.data.queue.PhotoProcessing
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class PhotoQueueTest : DataTest() {
    private val queue get() = notebook.data.photoQueue
    private val dao get() = notebook.database.photos()

    @Test
    fun photosAddedWhileProcessingGoToTheEndOfTheSameBatch() =
        runBlocking {
            val first = queue.enqueue(listOf(notebook.newPhoto(), notebook.newPhoto()))
            assertEquals(first[0], queue.claimNext()?.id)
            val later = queue.enqueue(listOf(notebook.newPhoto()))

            val progress = checkNotNull(queue.observeCurrent().first())
            assertEquals(3, progress.total)
            assertEquals(0, progress.finished)
            assertEquals(
                first + later,
                queue.observePhotos(progress.batchId).first().map { it.id },
            )
            assertEquals(first[1], queue.claimNext()?.id)
            assertEquals(later[0], queue.claimNext()?.id)
            assertNull(queue.claimNext())
        }

    @Test
    fun aRepeatedRequestKeyWritesNothingAndReturnsTheFirstIds() =
        runBlocking {
            val ids = queue.enqueue(listOf(notebook.newPhoto(), notebook.newPhoto()), "istek")
            repeat(PhotoProcessing.MAX_ATTEMPTS) {
                queue.claimNext()
                queue.fail(ids[0])
            }
            assertTrue(queue.retry(ids[0]))

            assertEquals(ids, queue.enqueue(listOf(notebook.newPhoto()), "istek"))
            assertEquals(ids, queue.enqueue(emptyList(), "istek"))
            assertEquals(2, notebook.count("photos"))

            assertTrue(queue.discard(ids[0]))
            assertEquals(listOf(ids[1]), queue.enqueue(listOf(notebook.newPhoto()), "istek"))
            assertTrue(queue.discard(ids[1]))
            val again = queue.enqueue(listOf(notebook.newPhoto()), "istek")
            assertFalse(again.single() in ids)
        }

    @Test
    fun concurrentCallsWithOneRequestKeyAddASinglePhoto() =
        runBlocking {
            val photos = List(20) { notebook.newPhoto() }
            val results = photos.map { async(Dispatchers.IO) { queue.enqueue(listOf(it), "istek") } }.awaitAll()

            assertEquals(1, results.toSet().size)
            assertEquals(1, notebook.count("photos"))
        }

    @Test
    fun photosWithoutARequestKeyAreNeverMerged() =
        runBlocking {
            val photo = notebook.newPhoto()

            assertFalse(queue.enqueue(listOf(photo)) == queue.enqueue(listOf(photo)))
            assertEquals(2, notebook.count("photos"))
            assertEquals(emptyList<String>(), queue.enqueue(emptyList(), "bos"))
        }

    @Test
    fun onlyFilesWithoutARecordAreDeleted() =
        runBlocking {
            val stored = notebook.newPhoto()
            queue.enqueue(listOf(stored))
            val loose = notebook.file(StoreFolder.ORIGINALS)

            queue.deleteUnreferenced(listOf(stored.originalFile, loose))

            assertTrue(notebook.files.file(stored.originalFile).isFile)
            assertFalse(notebook.files.file(loose).isFile)
        }

    @Test
    fun getReturnsTheStoredPhotoOrNull() =
        runBlocking {
            val id = queue.enqueue(listOf(notebook.newPhoto())).single()

            assertEquals(dao.get(id)?.originalFile, queue.get(id)?.originalFile)
            assertEquals(id, queue.get(id)?.id)
            assertNull(queue.get("yok"))
        }

    @Test
    fun concurrentClaimsNeverHandOutAPhotoTwice() =
        runBlocking {
            val ids = queue.enqueue(List(40) { notebook.newPhoto() })
            val claimed =
                List(60) { async(Dispatchers.IO) { queue.claimNext()?.id } }.awaitAll().filterNotNull()

            assertEquals(40, claimed.size)
            assertEquals(ids.toSet(), claimed.toSet())
        }

    @Test
    fun completingWritesQuestionsOnceAndFinishesTheBatch() =
        runBlocking {
            queue.enqueue(listOf(NewPhoto(notebook.file(StoreFolder.ORIGINALS), PhotoSource.SHARE, Subject.SCIENCE)))
            val photo = checkNotNull(queue.claimNext())
            queue.updateStep(photo.id, ProcessingStep.SHADOW)
            assertEquals(ProcessingStep.SHADOW, dao.get(photo.id)?.step)

            val draft = notebook.newQuestion(AiTags(subject = Subject.MATH, topicId = "math-x"))
            val offline = NewQuestion(notebook.image(), tagState = TagState.PENDING, saved = true)
            val ids = queue.complete(photo.id, listOf(draft, offline))
            assertEquals(emptyList<String>(), queue.complete(photo.id, listOf(notebook.newQuestion())))

            assertEquals(2, notebook.count("questions"))
            val first = checkNotNull(notebook.data.questions.get(ids[0]))
            assertEquals(QuestionStatus.DRAFT, first.status)
            assertEquals(Subject.SCIENCE, first.subject)
            assertNull("ipucuyla çelişen dersin konusu alınmaz", first.topicId)
            assertNull(first.nextDueDay)
            val second = checkNotNull(notebook.data.questions.get(ids[1]))
            assertEquals(QuestionStatus.SAVED, second.status)
            assertEquals(notebook.clock.instant.epochSecond / 86_400 + 1, second.nextDueDay)

            val done = queue.unnotified().single()
            assertEquals(listOf(1, 1, 1, 2), listOf(done.total, done.finished, done.ready, done.questions))
            queue.markNotified(done.batchId)
            assertTrue(queue.unnotified().isEmpty())
            queue.enqueue(listOf(notebook.newPhoto()))
            assertEquals("biten partiye eklenmez", 1, queue.observeCurrent().first()?.total)
        }

    @Test
    fun aFailureInTheMiddleOfCompletingLeavesNoQuestionBehind() =
        runBlocking {
            queue.enqueue(listOf(notebook.newPhoto()))
            val photo = checkNotNull(queue.claimNext())
            notebook.sql("CREATE TRIGGER stop BEFORE UPDATE ON photos BEGIN SELECT RAISE(ABORT, 'x'); END")

            assertThrows(Exception::class.java) {
                runBlocking { queue.complete(photo.id, listOf(notebook.newQuestion())) }
            }
            assertEquals(0, notebook.count("questions"))
            assertEquals(PhotoState.PROCESSING, dao.get(photo.id)?.state)
        }

    @Test
    fun thirdFailedAttemptMarksThePhotoFailedAndRetryResetsIt() =
        runBlocking {
            val id = queue.enqueue(listOf(notebook.newPhoto())).single()
            val states =
                List(3) {
                    queue.claimNext()
                    queue.fail(id)
                }
            assertEquals(listOf(PhotoState.QUEUED, PhotoState.QUEUED, PhotoState.FAILED), states)
            assertNull(queue.claimNext())
            assertEquals(1, queue.observeCurrent().first()?.failed)
            assertNotNull(queue.observeCurrent().first()?.finishedAt)

            assertTrue(queue.retry(id))
            assertFalse(queue.retry(id))
            assertEquals(1, queue.claimNext()?.attempts)
        }

    @Test
    fun interruptedPhotosReturnToTheQueueUntilAttemptsRunOut() =
        runBlocking {
            val id = queue.enqueue(listOf(notebook.newPhoto())).single()
            queue.claimNext()
            queue.release(id)
            assertEquals(0, dao.get(id)?.attempts)

            repeat(2) {
                queue.claimNext()
                queue.recoverInterrupted()
                assertEquals(PhotoState.QUEUED, dao.get(id)?.state)
            }
            queue.claimNext()
            queue.recoverInterrupted()
            assertEquals(PhotoState.FAILED, dao.get(id)?.state)
        }

    @Test
    fun aGoodRetakeReplacesTheBadPhotoAndItsFile() =
        runBlocking {
            val old = queue.enqueue(listOf(notebook.newPhoto())).single()
            val oldFile = checkNotNull(queue.claimNext()).originalFile
            queue.markRetake(old, RetakeReason.EdgeCut(PageEdge.LEFT))
            val marked = queue.observeProblems().first().single()
            assertEquals("edge", marked.retakeCode)
            assertEquals(PageEdge.LEFT, marked.retakeEdge)
            assertEquals(RetakeReason.EdgeCut(PageEdge.LEFT), marked.retakeReason)

            queue.enqueue(listOf(notebook.newPhoto(replaces = old)))
            assertTrue(queue.observeProblems().first().isEmpty())
            assertEquals(1, queue.observeCurrent().first()?.total)
            assertTrue(notebook.exists(oldFile))

            val fresh = checkNotNull(queue.claimNext())
            queue.complete(fresh.id, listOf(notebook.newQuestion()))
            assertNull(dao.get(old))
            assertFalse(notebook.exists(oldFile))
            assertEquals(1, notebook.count("batches"))
        }

    @Test
    fun forceKeepReprocessesTheSamePhotoAsLowQuality() =
        runBlocking {
            val id = queue.enqueue(listOf(notebook.newPhoto())).single()
            queue.claimNext()
            queue.markRetake(id, RetakeReason.Blurry)

            assertTrue(queue.forceKeep(id))
            val photo = checkNotNull(queue.claimNext())
            assertTrue(photo.forceKeep)
            val question = queue.complete(photo.id, listOf(notebook.newQuestion())).single()
            assertTrue(checkNotNull(notebook.data.questions.get(question)).lowQuality)
        }

    @Test
    fun reprocessingWithRegionsDropsDraftsButNeverSavedQuestions() =
        runBlocking {
            val draft = notebook.addQuestions(2, saved = false).first()
            val question = checkNotNull(notebook.data.questions.get(draft))
            val regions = listOf(NormRect(0.0, 0.0, 1.0, 0.5))

            assertTrue(queue.reprocess(question.photoId, regions))
            assertEquals(0, notebook.count("questions"))
            assertFalse(notebook.exists(question.imageFile))
            assertEquals(regions, queue.claimNext()?.regions)

            val saved = notebook.addQuestions(saved = true).single()
            assertFalse(queue.reprocess(checkNotNull(notebook.data.questions.get(saved)).photoId, null))
            assertEquals(1, notebook.count("questions"))
        }

    @Test
    fun theUserDirectionSurvivesEnqueueAndReprocess() =
        runBlocking {
            val regions = listOf(NormRect(0.0, 0.0, 1.0, 0.5))
            val id = queue.enqueue(listOf(notebook.newPhoto().copy(regions = regions, regionTurns = 1))).single()
            assertEquals(1, queue.get(id)?.regionTurns)

            assertTrue(queue.reprocess(id, regions, 3))
            assertEquals(3, queue.get(id)?.regionTurns)

            assertTrue(queue.reprocess(id, null))
            assertNull(queue.get(id)?.regionTurns)
        }

    @Test
    fun discardRemovesAnUnusedPhotoButNotOneBeingProcessed() =
        runBlocking {
            val photo = notebook.newPhoto()
            val id = queue.enqueue(listOf(photo)).single()
            queue.claimNext()
            assertFalse(queue.discard(id))

            queue.markRetake(id, RetakeReason.NoQuestion)
            assertTrue(queue.discard(id))
            assertFalse(notebook.exists(photo.originalFile))
            assertEquals(0, notebook.count("photos") + notebook.count("batches"))
        }

    @Test
    fun emptyInputAndUnsafePathsAreHandled() =
        runBlocking {
            assertTrue(queue.enqueue(emptyList()).isEmpty())
            assertEquals(0, notebook.count("batches"))
            assertThrows(IllegalArgumentException::class.java) {
                runBlocking { queue.enqueue(listOf(NewPhoto("../x", PhotoSource.PDF))) }
            }
            assertThrows(IllegalArgumentException::class.java) {
                runBlocking { queue.complete("yok", emptyList()) }
            }
            assertNull(queue.fail("yok"))
        }
}
