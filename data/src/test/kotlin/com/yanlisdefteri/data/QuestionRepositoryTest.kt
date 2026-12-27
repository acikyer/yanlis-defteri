package com.yanlisdefteri.data

import com.yanlisdefteri.core.curriculum.CurriculumParser
import com.yanlisdefteri.core.model.Difficulty
import com.yanlisdefteri.core.model.MistakeReason
import com.yanlisdefteri.core.model.QuestionKind
import com.yanlisdefteri.core.model.Subject
import com.yanlisdefteri.core.model.TagField
import com.yanlisdefteri.core.notebook.EntryFilter
import com.yanlisdefteri.core.notebook.EntrySearch
import com.yanlisdefteri.core.report.BookStats
import com.yanlisdefteri.core.report.WeeklyReports
import com.yanlisdefteri.core.review.TopicStatuses
import com.yanlisdefteri.data.book.BookSave
import com.yanlisdefteri.data.db.DuplicateDecision
import com.yanlisdefteri.data.db.QuestionStatus
import com.yanlisdefteri.data.db.ReviewSource
import com.yanlisdefteri.data.db.TagState
import com.yanlisdefteri.data.files.StoreFolder
import com.yanlisdefteri.data.question.AiTags
import com.yanlisdefteri.data.question.Change
import com.yanlisdefteri.data.question.NewQuestion
import com.yanlisdefteri.data.question.QuestionPatch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class QuestionRepositoryTest : DataTest() {
    private val questions get() = notebook.data.questions
    private val books get() = notebook.data.books
    private val topic =
        CurriculumParser
            .bundled()
            .subject(Subject.MATH)
            ?.topics
            ?.first()

    private suspend fun row(id: String) = checkNotNull(questions.get(id))

    private suspend fun book(name: String) = (books.add(name, Subject.MATH) as BookSave.Saved).book

    @Test
    fun partialUpdateKeepsUntouchedFieldsAndNullClears() =
        runBlocking {
            val tags = AiTags(Subject.MATH, "t1", QuestionKind.FIGURE, Difficulty.HARD, 7, TagField.entries.toSet())
            val (first, second) = notebook.addQuestions(2, tags)
            val book = book("Soru bankası")
            questions.update(listOf(first), QuestionPatch(bookId = Change(book.id), testName = Change("62")))
            questions.update(listOf(first, second), QuestionPatch(mistakeReason = Change(MistakeReason.TIME)))

            val updated = row(first)
            assertEquals(book.id, updated.bookId)
            assertEquals("Test 62", updated.testName)
            assertEquals("t1", updated.topicId)
            assertEquals(7, updated.questionNo)
            assertEquals(Difficulty.HARD, updated.difficulty)
            assertEquals(MistakeReason.TIME, row(second).mistakeReason)
            assertNull(row(second).testName)

            questions.update(listOf(first), QuestionPatch(testName = Change(null), difficulty = Change(Difficulty.EASY)))
            assertNull(row(first).testName)
            assertEquals(book.id, row(first).bookId)
            assertEquals(TagField.entries.toSet() - TagField.DIFFICULTY, row(first).uncertainFields)
        }

    @Test
    fun changingTheSubjectDropsTheOldSubjectsTopic() =
        runBlocking {
            val id = notebook.addQuestions(tags = AiTags(Subject.MATH, "t1")).single()
            questions.update(listOf(id), QuestionPatch(subject = Change(Subject.MATH)))
            assertEquals("t1", row(id).topicId)

            questions.update(listOf(id), QuestionPatch(subject = Change(Subject.SCIENCE)))
            assertNull(row(id).topicId)
        }

    @Test
    fun lateAiTagsFillOnlyEmptyFieldsOfPendingQuestions() =
        runBlocking {
            notebook.data.photoQueue.enqueue(listOf(notebook.newPhoto()))
            val photo = checkNotNull(notebook.data.photoQueue.claimNext())
            val pending = NewQuestion(notebook.image(), tagState = TagState.PENDING, saved = true)
            val id =
                notebook.data.photoQueue
                    .complete(photo.id, listOf(pending))
                    .single()
            questions.update(listOf(id), QuestionPatch(difficulty = Change(Difficulty.EASY)))
            assertEquals(listOf(id), questions.observePendingTags().first().map { it.id })

            val tags =
                AiTags(Subject.MATH, "t1", difficulty = Difficulty.HARD, uncertain = setOf(TagField.TOPIC, TagField.DIFFICULTY))
            assertTrue(questions.applyAiTags(id, tags))
            assertFalse(questions.applyAiTags(id, AiTags(Subject.ENGLISH)))

            val filled = row(id)
            assertEquals(Subject.MATH, filled.subject)
            assertEquals("t1", filled.topicId)
            assertEquals(Difficulty.EASY, filled.difficulty)
            assertEquals(setOf(TagField.TOPIC), filled.uncertainFields)
            assertEquals(TagState.DONE, filled.tagState)
            questions.setTagState(id, TagState.FAILED)
            assertEquals(TagState.FAILED, row(id).tagState)
        }

    @Test
    fun unrecognisedTopicOfAKnownSubjectAsksForACheckUntilEnteredByHand() =
        runBlocking {
            val unknown = setOf(TagField.TOPIC)
            val known = notebook.addQuestions(tags = AiTags(Subject.MATH, uncertain = unknown)).single()
            val unnamed = notebook.addQuestions(tags = AiTags(uncertain = unknown)).single()
            assertEquals(unknown, row(known).uncertainFields)
            assertEquals(emptySet<TagField>(), row(unnamed).uncertainFields)

            questions.update(listOf(known), QuestionPatch(topicId = Change("t1")))

            assertEquals(emptySet<TagField>(), row(known).uncertainFields)
        }

    @Test
    fun savingDraftsStartsReviewOnlyOnce() =
        runBlocking {
            val id = notebook.addQuestions(saved = false).single()
            assertTrue(questions.observeEntries().first().isEmpty())
            questions.save(listOf(id, "yok"))
            val due = row(id).nextDueDay
            notebook.clock.advanceDays(5)
            questions.save(listOf(id))

            assertEquals(QuestionStatus.SAVED, row(id).status)
            assertEquals(due, row(id).nextDueDay)
            assertEquals(1, questions.observeByStatus(QuestionStatus.SAVED).first().size)
        }

    @Test
    fun theSharedOriginalSurvivesUntilItsLastQuestionIsDeleted() =
        runBlocking {
            val (first, second) = notebook.addQuestions(2)
            val original = checkNotNull(notebook.database.photos().get(row(first).photoId)).originalFile
            val solution = notebook.file(StoreFolder.SOLUTIONS)
            questions.setSolution(first, solution)
            notebook.data.reviews.answer(first, true, ReviewSource.CARD)
            val files = row(first).files

            questions.delete(listOf(first))
            assertTrue(files.none(notebook::exists))
            assertTrue(notebook.exists(original))
            assertEquals(0, notebook.count("reviews"))
            assertTrue(notebook.exists(row(second).imageFile))

            questions.delete(listOf(second))
            assertFalse(notebook.exists(original))
            assertEquals(0, notebook.count("photos") + notebook.count("batches"))
        }

    @Test
    fun replacingTheImageOrSolutionRemovesTheOldFiles() =
        runBlocking {
            val id = notebook.addQuestions().single()
            val old = row(id)
            val image = notebook.image(hash = 9)
            assertTrue(questions.replaceImage(id, image))
            assertEquals(image.imageFile, row(id).imageFile)
            assertArrayEquals(image.contentHash, notebook.features(id))
            assertFalse(notebook.exists(old.imageFile) || notebook.exists(old.thumbFile))

            val first = notebook.file(StoreFolder.SOLUTIONS)
            val second = notebook.file(StoreFolder.SOLUTIONS)
            questions.setSolution(id, first)
            questions.setSolution(id, second)
            assertFalse(notebook.exists(first))
            assertNotNull(row(id).solutionAddedAt)
            questions.setSolution(id, null)
            assertFalse(notebook.exists(second))
            assertNull(row(id).solutionAddedAt)
        }

    @Test
    fun deletingAQuestionDeletesItsFeatures() =
        runBlocking {
            val ids = notebook.addQuestions(2)

            questions.delete(listOf(ids[0]))

            assertEquals(1, notebook.count("question_features"))
            assertArrayEquals(byteArrayOf(1, 2, 3), notebook.features(ids[1]))
        }

    @Test
    fun similarQuestionsAreFoundAboveTheThresholdOnly() =
        runBlocking {
            val old = notebook.addQuestions().single()
            val fresh = notebook.addQuestions(saved = false).single()
            val same = { a: ByteArray, b: ByteArray -> if (a.contentEquals(b)) 1.0 else 0.2 }

            assertEquals(old, questions.findSimilar(notebook.features(fresh), fresh, 0.9, same)?.question?.id)
            assertNull(questions.findSimilar(byteArrayOf(7), fresh, 0.9, same))

            val before = row(fresh)
            assertEquals("aynı satır iki okumada eşit sayılır", before, row(fresh))
            questions.markDuplicate(fresh, old)
            assertNotEquals(before, row(fresh))
            questions.keepBoth(fresh)
            assertEquals(old, row(fresh).duplicateOfId)
            assertEquals(DuplicateDecision.KEEP_BOTH, row(fresh).duplicateDecision)
            questions.delete(listOf(old))
            assertNull(row(fresh).duplicateOfId)
        }

    @Test
    fun askedQuestionsLeaveTheTeacherList() =
        runBlocking {
            val id = notebook.addQuestions().single()
            questions.setAskTeacher(id, true)
            assertEquals(listOf(id), questions.observeTeacherList().first().map { it.id })

            questions.markAsked(id)
            assertTrue(questions.observeTeacherList().first().isEmpty())
            assertEquals(notebook.clock.millis(), row(id).askedAt)
            questions.setAskTeacher(id, true)
            assertNull(row(id).askedAt)
        }

    @Test
    fun savedQuestionsFeedTheNotebookCalculations() =
        runBlocking {
            val topicId = checkNotNull(topic).id
            val ids = notebook.addQuestions(3, AiTags(Subject.MATH, topicId))
            notebook.addQuestions(saved = false)
            val book = book("Işık Yayınları")
            questions.update(ids.take(2), QuestionPatch(bookId = Change(book.id), testName = Change("Test 4")))

            val entries = questions.observeEntries().first()
            val today = LocalDate.of(2026, 12, 20)
            assertEquals(3, entries.size)
            assertEquals(today, entries.first().createdOn)
            assertEquals(2, EntryFilter(book = "IŞIK YAYINLARI").apply(entries, today).size)
            assertEquals(2, EntrySearch(CurriculumParser.bundled()).search(entries, "ışık").size)
            assertEquals(3, TopicStatuses.byTopic(entries)[topicId]?.openCount)
            assertEquals(2, BookStats.of(entries).single().total)
            val events =
                notebook.data.reviews
                    .observeEvents()
                    .first()
            assertEquals(3, WeeklyReports.build(entries, events, today).current.newMistakes)
        }

    @Test
    fun bookNamesCollideIgnoringTurkishCaseAndSpacing() =
        runBlocking {
            val first = book("İnkılap  Işığı")
            notebook.clock.advanceDays(1)
            val second = book("Fen")
            assertEquals(BookSave.NameTaken(first), books.add(" inkılap ışığı ", null))
            assertEquals(BookSave.NameTaken(first), books.update(second.id, "İNKILAP IŞIĞI", null))
            assertEquals(BookSave.NotFound, books.update("yok", "Başka", null))
            assertEquals(listOf(second.id, first.id), books.observe().first().map { it.id })

            notebook.clock.advanceDays(1)
            val id = notebook.addQuestions().single()
            questions.update(listOf(id), QuestionPatch(bookId = Change(first.id)))
            assertEquals(
                first.id,
                books
                    .observe()
                    .first()
                    .first()
                    .id,
            )

            books.touch(second.id)
            notebook.clock.advanceDays(1)
            books.touch(first.id)
            assertEquals(
                first.id,
                books
                    .observe()
                    .first()
                    .first()
                    .id,
            )
            val photoId = row(id).photoId
            val batchId = checkNotNull(notebook.database.photos().get(photoId)).batchId
            assertEquals(listOf(id), questions.observeBatch(batchId).first().map { it.id })

            books.delete(first.id)
            assertNull(row(id).bookId)
        }
}
