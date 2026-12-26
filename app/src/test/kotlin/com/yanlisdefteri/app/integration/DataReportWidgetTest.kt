package com.yanlisdefteri.app.integration

import android.app.Application
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.yanlisdefteri.app.report.DataWeeklyReportSource
import com.yanlisdefteri.app.report.TopicCount
import com.yanlisdefteri.app.report.WeekCounts
import com.yanlisdefteri.app.report.activeCurriculum
import com.yanlisdefteri.app.time.currentDays
import com.yanlisdefteri.app.widget.DataWidgetSummarySource
import com.yanlisdefteri.app.widget.WidgetSummary
import com.yanlisdefteri.data.db.ReviewSource
import com.yanlisdefteri.data.files.StoreFolder
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import java.time.LocalDate

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(AndroidJUnit4::class)
@Config(application = Application::class)
class DataReportWidgetTest {
    @get:Rule
    val keyStore = FakeAndroidKeyStore()

    private val clock = MovableClock()
    private val data = testData(ApplicationProvider.getApplicationContext<Context>(), clock)
    private val days = MutableStateFlow(LocalDate.of(2026, 12, 23))
    private val source =
        DataWeeklyReportSource(
            data.questions,
            data.reviews,
            activeCurriculum(data.settings, data.files),
            days,
            "Bilinmeyen konu",
        )
    private val widget = DataWidgetSummarySource(data.questions, data.reviews, data.settings)

    private fun reports() = runBlocking { source.reports().first() }

    @Test
    fun emptyNotebookHasNoReports() {
        assertTrue(reports().isEmpty())
    }

    @Test
    fun activeWeeksAndTheCurrentWeekAreListedWithTopicNames() {
        val id =
            runBlocking {
                clock.moveTo("2026-12-08")
                data.addQuestion("mat.uslu-ifadeler")
            }
        runBlocking {
            clock.moveTo("2026-12-22")
            data.addQuestion("olmayan.konu")
            data.reviews.answer(id, solved = true, source = ReviewSource.CARD)
        }

        val weeks = reports()

        assertEquals(listOf("2026-12-21", "2026-12-07"), weeks.map { it.weekStart.toString() })
        assertEquals(listOf(1, 1), weeks.map { it.newMistakes })
        assertEquals(listOf(1, 0), weeks.map { it.solvedInReview })
        assertEquals(listOf(TopicCount("olmayan.konu", "Bilinmeyen konu", 1)), weeks.first().weakTopics)
        assertEquals(
            "Üslü İfadeler",
            weeks
                .last()
                .weakTopics
                .single()
                .name,
        )
        assertEquals(WeekCounts(0, 0), weeks.first().previous)

        days.value = LocalDate.of(2026, 12, 28)
        assertEquals(LocalDate.of(2026, 12, 28), reports().first().weekStart)
        assertEquals(3, reports().size)
    }

    @Test
    fun activitySavedWhileTheClockWasAheadStillLeavesThisWeek() {
        runBlocking {
            clock.moveTo("2027-02-10")
            data.addQuestion()
        }

        val week = reports().single()

        assertEquals("2026-12-21", week.weekStart.toString())
        assertEquals(0, week.newMistakes)
        assertNull(week.previous)
    }

    @Test
    fun oneVeryOldRecordDoesNotProduceThousandsOfWeeks() {
        runBlocking {
            clock.moveTo("1970-01-05")
            data.addQuestion()
        }

        val weeks = reports()

        assertEquals(listOf("2026-12-21", "1970-01-05"), weeks.map { it.weekStart.toString() })
        assertEquals(WeekCounts(0, 0), weeks.first().previous)
    }

    @Test
    fun uploadedCurriculumNamesTopicsAndABrokenOneIsNotIgnored() {
        runBlocking { data.addQuestion("ozel.konu") }
        val text =
            """{"version":1,"subjects":[{"id":"MATH","units":[{"id":"u","name":"Ünite",""" +
                """"topics":[{"id":"ozel.konu","name":"Özel Konu"}]}]}]}"""

        fun useCurriculum(content: String) =
            runBlocking {
                val path = data.files.write(StoreFolder.CURRICULUM, "json") { it.write(content.toByteArray()) }
                data.settings.updatePreferences { it.copy(curriculumFile = path) }
            }

        useCurriculum(text)
        assertEquals(
            "Özel Konu",
            reports()
                .first()
                .weakTopics
                .single()
                .name,
        )

        useCurriculum("bozuk")
        try {
            reports()
            fail("Bozuk konu listesi hata vermeli")
        } catch (expected: IllegalArgumentException) {
            assertTrue(expected.message.orEmpty().contains("Konu listesi"))
        }
    }

    @Test
    fun widgetCountsFollowGoalDueCardsAndAnswers() {
        fun summary(day: String) = runBlocking { widget.summary(LocalDate.parse(day)) }

        assertEquals(WidgetSummary(0, 10, 0, notebookEmpty = true), summary("2026-12-23"))
        val ids = runBlocking { List(3) { data.addQuestion() } }
        assertEquals(WidgetSummary(0, 10, 0, notebookEmpty = false), summary("2026-12-23"))
        assertEquals(WidgetSummary(3, 10, 0, notebookEmpty = false), summary("2026-12-24"))

        runBlocking {
            data.settings.updatePreferences { it.copy(dailyGoal = 2) }
            clock.moveTo("2026-12-24")
            data.reviews.answer(ids.first(), solved = true, source = ReviewSource.CARD)
        }

        assertEquals(WidgetSummary(1, 2, 1, notebookEmpty = false), summary("2026-12-24"))
    }

    @Test
    fun currentDaysEmitsOnlyWhenTheDayChanges() =
        runTest {
            val seen = mutableListOf<LocalDate>()
            val job = launch { currentDays(clock, checkMillis = 1_000).toList(seen) }
            runCurrent()
            advanceTimeBy(5_000)
            clock.moveTo("2026-12-24")
            advanceTimeBy(1_001)
            job.cancel()

            assertEquals(listOf("2026-12-23", "2026-12-24"), seen.map { it.toString() })
        }
}
