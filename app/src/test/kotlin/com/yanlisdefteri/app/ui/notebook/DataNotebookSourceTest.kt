package com.yanlisdefteri.app.ui.notebook

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.yanlisdefteri.app.testing.StoredNotebook
import com.yanlisdefteri.app.testing.await
import com.yanlisdefteri.core.curriculum.CurriculumParser
import com.yanlisdefteri.core.model.MistakeReason
import com.yanlisdefteri.core.model.Subject
import com.yanlisdefteri.data.question.AiTags
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate

@RunWith(AndroidJUnit4::class)
class DataNotebookSourceTest {
    private val stored = StoredNotebook()
    private val source = DataNotebookSource(stored.data, stored.curriculum)
    private val topic =
        checkNotNull(CurriculumParser.bundled().subject(Subject.MATH))
            .topics
            .first()
    private val tags = AiTags(Subject.MATH, topic.id)

    private fun questions(condition: (List<NotebookQuestion>) -> Boolean) = source.questions.await(condition)

    private fun byId(id: String) = questions { list -> list.any { it.id == id } }.first { it.id == id }

    @Test
    fun savedQuestionsAppearNewestFirstAndDraftsStayOut() =
        runBlocking {
            val older = stored.addQuestions(tags = tags).single()
            stored.clock.now = stored.clock.now.plusSeconds(86_400)
            val newer = stored.addQuestions().single()
            stored.addQuestions(saved = false)

            val list = questions { it.size == 2 }

            assertEquals(listOf(newer, older), list.map { it.id })
            val first = list.last()
            assertEquals(topic.name, first.topicName)
            assertEquals(LocalDate.of(2026, 12, 25), first.addedOn)
            assertEquals(LocalDate.of(2026, 12, 26), first.nextReviewOn)
            assertTrue(stored.exists(first.imagePath))
            assertNull(list.first().subject)
        }

    @Test
    fun bulkTaggingChangesOnlyTheTouchedFields() =
        runBlocking {
            val (first, second) = stored.addQuestions(2, tags)

            source.applyTags(setOf(first), TagPatch(testName = "Test 4", reason = MistakeReason.TIME))

            val changed = questions { list -> list.any { it.testName == "Test 4" } }
            val touched = changed.first { it.id == first }
            assertEquals(Subject.MATH to topic.id, touched.subject to touched.topicId)
            assertEquals(MistakeReason.TIME, touched.reason)
            val other = changed.first { it.id == second }
            assertNull(other.testName)
            assertNull(other.reason)
        }

    @Test
    fun changingTheSubjectClearsTheTopic() =
        runBlocking {
            val id = stored.addQuestions(tags = tags).single()

            source.applyTags(setOf(id), TagPatch(subject = Subject.SCIENCE))

            val question = questions { list -> list.any { it.subject == Subject.SCIENCE } }.single()
            assertNull(question.topicId)
            assertNull(question.topicName)
        }

    @Test
    fun newBookIsAddedOnceAndAnExistingNameIsReused() =
        runBlocking {
            val (first, second) = stored.addQuestions(2)

            source.applyTags(setOf(first), TagPatch(bookName = "Işık Yayınları"))
            source.applyTags(setOf(second), TagPatch(bookName = "ışık  yayınları"))

            val list = questions { all -> all.all { it.bookName != null } }
            assertEquals(listOf("Işık Yayınları", "Işık Yayınları"), list.map { it.bookName })
            assertEquals(
                1,
                stored.data.books
                    .observe()
                    .first()
                    .size,
            )
        }

    @Test
    fun askedQuestionLeavesTheTeacherListAndUndoBringsItBack() =
        runBlocking {
            val id = stored.addQuestions().single()
            source.setAskTeacher(id, true)
            assertTrue(byId(id).askTeacher)

            source.setAskTeacher(id, false)
            questions { list -> list.none { it.askTeacher } }
            assertTrue(checkNotNull(stored.data.questions.get(id)).askedAt != null)

            source.setAskTeacher(id, true)
            questions { list -> list.any { it.askTeacher } }
            assertNull(checkNotNull(stored.data.questions.get(id)).askedAt)
        }
}
