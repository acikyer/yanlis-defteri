package com.yanlisdefteri.app.ui.home

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.yanlisdefteri.app.testing.StoredNotebook
import com.yanlisdefteri.app.testing.await
import com.yanlisdefteri.core.curriculum.CurriculumParser
import com.yanlisdefteri.core.model.RetakeReason
import com.yanlisdefteri.core.model.Subject
import com.yanlisdefteri.data.db.ReviewSource
import com.yanlisdefteri.data.question.AiTags
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.yield
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.time.Instant

@RunWith(AndroidJUnit4::class)
class DataHomeSourceTest {
    private val stored = StoredNotebook()
    private val source = DataHomeSource(stored.data, stored.curriculum, stored.clock)
    private val topic =
        checkNotNull(CurriculumParser.bundled().subject(Subject.MATH))
            .topics
            .first()

    private fun summary(condition: (HomeSummary) -> Boolean) = source.summary.await(condition)

    private fun tomorrow() {
        stored.clock.now = stored.clock.now.plusSeconds(86_400)
    }

    @Test
    fun emptyStoreGivesAnEmptySummary() {
        assertEquals(HomeSummary(0, 0, null, 0, 10, 0, null), summary { true })
    }

    @Test
    fun aRestoreUpdatesTheCorruptNoticeWhileSubscribed() =
        runBlocking {
            val context = ApplicationProvider.getApplicationContext<Context>()
            val backup = ByteArrayOutputStream().also { stored.data.backup.export(it) }.toByteArray()
            val database = context.databaseList().single { it.endsWith(".db") }
            File("${context.getDatabasePath(database).path}.corrupt-1").writeText("x")
            val seen = Channel<HomeSummary>(Channel.UNLIMITED)
            val collecting = launch(Dispatchers.Default) { source.summary.collect { seen.send(it) } }
            val before = withTimeout(10_000) { seen.receive() }
            assertEquals("$database.corrupt-1", before.corruptCopy)
            assertFalse(before.restoredAfterCorruption)

            stored.data.backup.restore(ByteArrayInputStream(backup))

            val after =
                withTimeout(10_000) {
                    var next = seen.receive()
                    while (!next.restoredAfterCorruption) next = seen.receive()
                    next
                }
            assertEquals(before.corruptCopy, after.corruptCopy)
            collecting.cancel()
        }

    @Test
    fun countsSavedAndDraftQuestions() =
        runBlocking {
            stored.addQuestions(2)
            stored.addQuestions(3, saved = false)

            val summary = summary { it.draftCount == 3 }

            assertEquals(2, summary.savedCount)
            assertNull(summary.processing)
        }

    @Test
    fun runningBatchIsShownAndAFinishedOneIsNot() =
        runBlocking {
            stored.enqueue(2)
            val first = checkNotNull(stored.data.photoQueue.claimNext())
            stored.data.photoQueue.markRetake(first.id, RetakeReason.Blurry)
            assertEquals(ProcessingProgress(1, 2), summary { it.processing?.done == 1 }.processing)

            val second = checkNotNull(stored.data.photoQueue.claimNext())
            stored.data.photoQueue.markRetake(second.id, RetakeReason.Blurry)

            assertNull(summary { it.processing == null }.processing)
        }

    @Test
    fun reviewCountFollowsTheDailyGoalAndAnswers() =
        runBlocking {
            val ids = stored.addQuestions(3)
            stored.data.settings.updatePreferences { it.copy(dailyGoal = 2) }
            tomorrow()
            assertEquals(2, summary { it.dailyGoal == 2 }.dueToday)

            stored.data.reviews.answer(ids.first(), true, ReviewSource.CARD)

            val summary = summary { it.doneToday == 1 }
            assertEquals(1, summary.dueToday)
        }

    @Test
    fun thirdMistakeOnATopicInTheMonthWarnsAndUnknownTopicsStayHidden() =
        runBlocking {
            stored.addQuestions(3, AiTags(Subject.MATH, "bilinmeyen"))
            assertNull(summary { it.savedCount == 3 }.repeatedMistake)
            stored.addQuestions(4, AiTags(Subject.MATH, topic.id))

            val warning = summary { it.repeatedMistake != null }.repeatedMistake

            assertEquals(RepeatedMistake(topic.id, topic.name, 4), warning)
        }

    @Test
    fun unknownTopicWithMoreMistakesDoesNotHideAListedOne() =
        runBlocking {
            stored.addQuestions(5, AiTags(Subject.MATH, "bilinmeyen"))
            stored.addQuestions(4, AiTags(Subject.MATH, topic.id))

            val summary = summary { it.savedCount == 9 }

            assertEquals(RepeatedMistake(topic.id, topic.name, 4), summary.repeatedMistake)
        }

    @Test
    fun dayChangesAtMidnightWhileSubscribed() =
        runBlocking {
            stored.clock.now = Instant.parse("2026-12-25T23:59:58Z")
            stored.addQuestions()
            val next = async { withTimeout(10_000) { source.summary.first { it.dueToday == 1 } } }
            assertEquals(0, summary { it.savedCount == 1 }.dueToday)
            yield()

            stored.clock.now = Instant.parse("2026-12-26T00:00:01Z")

            assertEquals(1, next.await().dueToday)
        }
}
