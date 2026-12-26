package com.yanlisdefteri.app.review

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.yanlisdefteri.app.testing.StoredNotebook
import com.yanlisdefteri.app.testing.await
import com.yanlisdefteri.core.curriculum.CurriculumParser
import com.yanlisdefteri.core.model.Subject
import com.yanlisdefteri.data.files.StoreFolder
import com.yanlisdefteri.data.question.AiTags
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate
import java.time.LocalTime

@RunWith(AndroidJUnit4::class)
class DataReviewGatewayTest {
    private val stored = StoredNotebook()
    private val gateway = DataReviewGateway(stored.data, stored.curriculum, stored.clock, "Konu seçilmedi")
    private val settings = DataReviewSettingsGateway(stored.data.settings)
    private val topic =
        checkNotNull(CurriculumParser.bundled().subject(Subject.MATH))
            .topics
            .first()

    private fun today(): LocalDate = LocalDate.now(stored.clock)

    private fun tomorrow() {
        stored.clock.now = stored.clock.now.plusSeconds(86_400)
    }

    @Test
    fun dueCardsKeepDataOrderAndResolveTheirNames() =
        runBlocking {
            val named = stored.addQuestions(tags = AiTags(Subject.MATH, topic.id)).single()
            stored.clock.now = stored.clock.now.plusSeconds(1)
            val subjectOnly = stored.addQuestions(tags = AiTags(Subject.SCIENCE, "bilinmeyen")).single()
            stored.clock.now = stored.clock.now.plusSeconds(1)
            val untagged = stored.addQuestions().single()
            stored.addQuestions(saved = false)
            assertTrue(gateway.dueCards(today()).isEmpty())
            tomorrow()

            val cards = gateway.dueCards(today())

            assertEquals(listOf(named, subjectOnly, untagged), cards.map { it.questionId })
            assertEquals(listOf(topic.name, "Fen", "Konu seçilmedi"), cards.map { it.topicName })
            assertTrue(cards.first().image.isFile)
            assertNull(cards.first().solutionImage)
            assertNull(cards.first().lastResult)
        }

    @Test
    fun cardsCarrySolutionAndTheLatestAnswer() =
        runBlocking {
            val (id, other) = stored.addQuestions(2)
            val solution = stored.data.files.write(StoreFolder.SOLUTIONS, "jpg") { it.write(1) }
            stored.data.questions.setSolution(id, solution)
            gateway.recordResult(id, false, today())
            tomorrow()
            gateway.recordResult(id, true, today())

            val cards = gateway.cards(listOf(id, other)).associateBy { it.questionId }

            val card = checkNotNull(cards[id])
            assertEquals(stored.data.files.file(solution), card.solutionImage)
            assertEquals(LocalDate.of(2026, 12, 25), card.solutionAddedOn)
            assertEquals(LastResult(true, today()), card.lastResult)
            assertNull(checkNotNull(cards[other]).lastResult)
        }

    @Test
    fun deletedAndDraftQuestionsAreLeftOutAndNotWritten() =
        runBlocking {
            val id = stored.addQuestions().single()
            val draft = stored.addQuestions(saved = false).single()
            stored.data.questions.delete(listOf(id))

            assertTrue(gateway.cards(listOf(id, draft)).isEmpty())
            assertFalse(gateway.recordResult(id, true, today()))
            assertTrue(
                stored.data.reviews
                    .observeEvents()
                    .first()
                    .isEmpty(),
            )
        }

    @Test
    fun progressCountsDueAndAnsweredQuestions() =
        runBlocking {
            val id = stored.addQuestions(3).first()
            tomorrow()
            assertEquals(ReviewProgress(3, 0), gateway.progress(today()).first())

            assertTrue(gateway.recordResult(id, true, today()))

            assertEquals(ReviewProgress(2, 1), gateway.progress(today()).await { it.doneToday == 1 })
        }

    @Test
    fun savingSettingsChangesOnlyTheReviewFields() =
        runBlocking {
            assertEquals(ReviewSettings(10, true, LocalTime.of(18, 0)), settings.settings.first())
            stored.data.settings.updatePreferences { it.copy(lastTestName = "Test 4") }

            settings.save(ReviewSettings(5, false, LocalTime.of(21, 45)))

            assertEquals(ReviewSettings(5, false, LocalTime.of(21, 45)), settings.settings.first())
            val preferences =
                stored.data.settings.settings
                    .first()
                    .preferences
            assertEquals("Test 4", preferences.lastTestName)
            assertEquals(1305, preferences.reminderMinutes)
        }
}
