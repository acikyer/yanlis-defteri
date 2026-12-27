package com.yanlisdefteri.app.ui.tagging

import com.yanlisdefteri.app.processing.LabelProblem
import com.yanlisdefteri.core.model.Difficulty
import com.yanlisdefteri.core.model.MistakeReason
import com.yanlisdefteri.core.model.Subject
import com.yanlisdefteri.core.model.TagField
import com.yanlisdefteri.data.book.BookSave
import com.yanlisdefteri.data.db.QuestionStatus
import com.yanlisdefteri.data.db.TagState
import com.yanlisdefteri.data.question.AiTags
import com.yanlisdefteri.data.question.QuestionPatch
import com.yanlisdefteri.data.question.QuestionRepository
import com.yanlisdefteri.data.settings.SettingsRepository
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.io.File
import java.time.LocalDate
import java.util.concurrent.Executors

@RunWith(RobolectricTestRunner::class)
class DataTaggingGatewayTest {
    private val notebook = TaggingNotebook()
    private val gateway = notebook.gateway
    private val data = notebook.data
    private val math =
        notebook.curriculum
            .subject(Subject.MATH)!!
            .topics
            .first()
            .id

    private suspend fun info(
        id: String,
        source: TaggingGateway = gateway,
    ) = checkNotNull(source.observe(id).first())

    private suspend fun book(name: String): String = gateway.addBook(name, Subject.MATH)

    @Test
    fun onlyAQuestionWaitingForItsLabelCarriesTheReason() =
        runBlocking {
            val waiting = notebook.addQuestion(tagState = TagState.PENDING)
            val labelled = notebook.addQuestion()
            val gateway = notebook.newGateway(labelProblem = LabelProblem.REJECTED)

            assertEquals(LabelProblem.REJECTED, gateway.observe(waiting).first()?.labelProblem)
            assertNull(gateway.observe(labelled).first()?.labelProblem)
        }

    @Test
    fun draftIsMappedWithUncertainNumberAndAiExplanation() =
        runBlocking {
            val tags = AiTags(Subject.MATH, math, questionNo = 7, uncertain = setOf(TagField.NUMBER, TagField.TOPIC))

            val info = info(notebook.addQuestion(tags))

            assertEquals("7", info.tags.questionNumber)
            assertEquals(setOf(InfoField.QUESTION_NUMBER, InfoField.TOPIC), info.needsReview)
            assertTrue(info.taggedByAi)
            assertTrue(info.isNew)
            assertNull(info.reviewStatus)
            assertTrue(File(checkNotNull(info.imagePath)).isFile)
        }

    @Test
    fun tagStatesAndSavedQuestionsAreDescribed() =
        runBlocking {
            val pending = info(notebook.addQuestion(tagState = TagState.PENDING))
            val failed = info(notebook.addQuestion(tagState = TagState.FAILED))
            val empty = info(notebook.addQuestion())
            val saved = info(notebook.addQuestion(saved = true))

            assertTrue(pending.labelPending)
            assertFalse(failed.labelPending || failed.taggedByAi)
            assertFalse(empty.taggedByAi)
            assertFalse(saved.isNew)
            assertEquals(ReviewStatus.NextReview(LocalDate.of(2026, 12, 21)), saved.reviewStatus)
        }

    @Test
    fun topicsCarryUnitNamesFromTheCurriculum() =
        runBlocking {
            val unit =
                notebook.curriculum
                    .subject(Subject.MATH)!!
                    .units
                    .first()

            val topics = gateway.topics.first().getValue(Subject.MATH)

            assertEquals(TopicOption(unit.topics.first().id, unit.topics.first().name, unit.name), topics.first())
        }

    @Test
    fun saveWritesOnlyTouchedFieldsAndKeepsADraftADraft() =
        runBlocking {
            val uncertain = setOf(TagField.NUMBER, TagField.DIFFICULTY)
            val id =
                notebook.addQuestion(
                    AiTags(Subject.MATH, math, difficulty = Difficulty.EASY, questionNo = 3, uncertain = uncertain),
                )
            val tags = QuestionTags(questionNumber = "12", mistakeReason = MistakeReason.TIME)

            gateway.save(id, tags, setOf(InfoField.QUESTION_NUMBER, InfoField.MISTAKE_REASON), askTeacher = true)

            val stored = notebook.question(id)
            assertEquals(12, stored.questionNo)
            assertEquals(MistakeReason.TIME, stored.mistakeReason)
            assertEquals(Difficulty.EASY, stored.difficulty)
            assertEquals(math, stored.topicId)
            assertEquals(setOf(TagField.DIFFICULTY), stored.uncertainFields)
            assertEquals(QuestionStatus.DRAFT, stored.status)
            assertTrue(stored.askTeacher)
            assertNull(
                data.settings.settings
                    .first()
                    .preferences.lastTestName,
            )
        }

    @Test
    fun changingSubjectWithoutATopicClearsTheTopic() =
        runBlocking {
            val id = notebook.addQuestion(AiTags(Subject.MATH, math))

            gateway.save(id, QuestionTags(subject = Subject.SCIENCE), setOf(InfoField.SUBJECT), askTeacher = false)

            assertEquals(Subject.SCIENCE, notebook.question(id).subject)
            assertNull(notebook.question(id).topicId)
        }

    @Test
    fun touchedBookAndTestBecomeTheNextPrefill() =
        runBlocking {
            val id = notebook.addQuestion()
            val bookId = book("Deneme")

            gateway.save(id, QuestionTags(bookId = bookId, test = "12A"), setOf(InfoField.BOOK, InfoField.TEST), false)

            assertEquals(LastBookAndTest(bookId, "12A"), gateway.lastBookAndTest())
            assertEquals(bookId, notebook.question(id).bookId)
        }

    @Test
    fun deletedBookIsNeitherOfferedNorWritten() =
        runBlocking {
            val id = notebook.addQuestion()
            val bookId = book("Silinecek")
            gateway.save(id, QuestionTags(bookId = bookId), setOf(InfoField.BOOK), false)
            data.books.delete(bookId)

            assertNull(gateway.lastBookAndTest())
            gateway.save(id, QuestionTags(bookId = bookId), setOf(InfoField.BOOK), false)

            assertNull(notebook.question(id).bookId)
        }

    @Test
    fun takenBookNameSelectsTheExistingBookAndLastUsedComesFirst() =
        runBlocking {
            val first = book("Işık Kitabı")
            val second = book("Deneme")
            assertEquals(first, book("IŞIK  kitabı"))

            gateway.save(notebook.addQuestion(), QuestionTags(bookId = first), setOf(InfoField.BOOK), false)

            val books = gateway.books.first()
            assertEquals(listOf(first, second), books.map { it.id })
            assertEquals(listOf(true, false), books.map { it.lastUsed })
            assertTrue(data.books.add("deneme", null) is BookSave.NameTaken)
        }

    @Test
    fun deleteRemovesTheQuestion() =
        runBlocking {
            val id = notebook.addQuestion()

            gateway.delete(id)

            assertNull(gateway.observe(id).first())
            assertNull(data.questions.get(id))
        }

    @Test
    fun missingQuestionIsNull() =
        runBlocking {
            assertNull(gateway.observe("yok").first())
            assertNotNull(gateway.books.first())
        }

    @Test
    fun aDraftTheUserSavedWithoutABookIsNoLongerNew() =
        runBlocking {
            val id = notebook.addQuestion()
            assertTrue(info(id).isNew)

            gateway.save(id, QuestionTags(), emptySet(), askTeacher = false)

            assertFalse(info(id).isNew)
            assertEquals(QuestionStatus.DRAFT, notebook.question(id).status)
            // Uygulama yeniden açılınca işaret durur.
            assertFalse(info(id, notebook.newGateway()).isNew)
        }

    @Test
    fun rejectedOrOrphanedSaveFailsAndLeavesTheDraftNew() =
        runBlocking {
            val id = notebook.addQuestion()
            val rejecting =
                object : QuestionRepository by data.questions {
                    override suspend fun update(
                        questionIds: List<String>,
                        patch: QuestionPatch,
                    ) = false
                }
            val failing = notebook.newGateway(questions = rejecting)

            assertThrows(IllegalStateException::class.java) {
                runBlocking { failing.save(id, QuestionTags(test = "3"), setOf(InfoField.TEST), askTeacher = true) }
            }
            assertThrows(IllegalStateException::class.java) {
                runBlocking { gateway.save("yok", QuestionTags(), emptySet(), askTeacher = false) }
            }

            assertTrue(info(id).isNew)
            assertFalse(notebook.question(id).askTeacher)
        }

    @Test
    fun openFlowsReadSettingsOffTheCallingThread() {
        val readers = mutableSetOf<String>()
        val settings =
            object : SettingsRepository by data.settings {
                override val settings = data.settings.settings.onEach { readers += Thread.currentThread().name }
            }
        Executors.newSingleThreadExecutor { Thread(it, "tagging-io") }.asCoroutineDispatcher().use { io ->
            val offMain = notebook.newGateway(settings, io)
            runBlocking {
                offMain.books.first()
                offMain.lastBookAndTest()
            }
        }

        assertTrue(readers.isNotEmpty() && readers.all { it.startsWith("tagging-io") })
    }
}
