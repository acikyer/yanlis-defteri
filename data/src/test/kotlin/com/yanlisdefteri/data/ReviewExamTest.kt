package com.yanlisdefteri.data

import com.yanlisdefteri.core.model.Subject
import com.yanlisdefteri.data.db.ExamEntity
import com.yanlisdefteri.data.db.ExamState
import com.yanlisdefteri.data.db.ReviewSource
import com.yanlisdefteri.data.question.AiTags
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class ReviewExamTest : DataTest() {
    private val reviews get() = notebook.data.reviews
    private val exams get() = notebook.data.exams
    private val math = AiTags(Subject.MATH)
    private val start = LocalDate.of(2026, 12, 20)

    private suspend fun row(id: String) = checkNotNull(notebook.data.questions.get(id))

    private suspend fun answer(
        id: String,
        solved: Boolean,
    ) = checkNotNull(reviews.answer(id, solved, ReviewSource.CARD))

    @Test
    fun answersFollowTheScheduleAndAFailureResetsLearned() =
        runBlocking {
            val id = notebook.addQuestions().single()
            assertTrue(reviews.observeDue(start).first().isEmpty())
            assertEquals(listOf(id), reviews.observeDue(start.plusDays(1)).first().map { it.id })

            val gaps =
                List(3) {
                    notebook.clock.advanceDays(1)
                    val updated = answer(id, true)
                    checkNotNull(updated.nextDueDay) - start.toEpochDay() - (it + 1)
                }
            assertEquals(listOf(3L, 7L, 14L), gaps)
            assertNotNull(row(id).learnedAt)

            notebook.clock.advanceDays(1)
            val failed = answer(id, false)
            assertEquals(0, failed.streak)
            assertNull(failed.learnedAt)
            assertEquals(start.toEpochDay() + 5, failed.nextDueDay)
        }

    @Test
    fun solvingTwiceOnTheSameDayAdvancesOnce() =
        runBlocking {
            val (first, second) = notebook.addQuestions(2)
            answer(first, true)
            val again = answer(first, true)
            answer(second, false)

            assertEquals(1, again.streak)
            assertEquals(2, reviews.observeDoneCount(start).first())
            assertEquals(3, reviews.observeEvents().first().size)
            assertEquals(0, reviews.observeDoneCount(start.plusDays(1)).first())
        }

    @Test
    fun aFailureInBetweenDoesNotLetTheSameDayCountTwice() =
        runBlocking {
            val id = notebook.addQuestions().single()
            answer(id, true)
            answer(id, false)
            val last = answer(id, true)

            assertEquals(0, last.streak)
            assertEquals(start.toEpochDay() + 1, last.nextDueDay)
            assertEquals(start.toEpochDay(), last.lastSolvedDay)
        }

    private suspend fun startExam(): ExamEntity {
        notebook.addQuestions(tags = math)
        return checkNotNull(exams.start(Subject.MATH, 1, 600)).exam
    }

    private fun moveWallClock(seconds: Long) {
        notebook.clock.instant = notebook.clock.instant.plusSeconds(seconds)
    }

    @Test
    fun wallClockChangesDoNotTouchTheTimerInTheSameBoot() =
        runBlocking {
            val exam = startExam()
            notebook.boot.elapsed += 100_000
            moveWallClock(3_600)
            exams.expire()
            assertEquals(500_000L, exams.remainingMillis(exam))
            moveWallClock(-7_200)
            assertEquals(500_000L, exams.remainingMillis(exam))
            notebook.boot.elapsed += 500_000
            exams.expire()
            val stopped = checkNotNull(exams.observe(exam.id).first()).exam
            assertEquals(ExamState.MARKING, stopped.state)
            assertEquals(0L, exams.remainingMillis(stopped))
        }

    @Test
    fun afterARebootTheWallClockDecidesAndNeverGivesExtraTime() =
        runBlocking {
            val exam = startExam()
            notebook.boot.count = 2
            notebook.boot.elapsed = 5
            moveWallClock(100)
            assertEquals(500_000L, exams.remainingMillis(exam))
            moveWallClock(-3_600)
            assertEquals(600_000L, exams.remainingMillis(exam))
            moveWallClock(7_200)
            assertEquals(0L, exams.remainingMillis(exam))
        }

    @Test
    fun draftsCannotBeAnsweredAndAFailedEventWriteKeepsTheState() {
        runBlocking {
            val draft = notebook.addQuestions(saved = false).single()
            assertNull(reviews.answer(draft, true, ReviewSource.QR))

            val saved = notebook.addQuestions().single()
            notebook.sql("CREATE TRIGGER stop BEFORE INSERT ON reviews BEGIN SELECT RAISE(ABORT, 'x'); END")
            assertThrows(Exception::class.java) { runBlocking { answer(saved, true) } }
            assertEquals(0, row(saved).streak)
        }
    }

    @Test
    fun examsPreferDueAndUnlearnedQuestions() =
        runBlocking {
            val learned = notebook.addQuestions(tags = math).single()
            repeat(3) {
                notebook.clock.advanceDays(1)
                answer(learned, true)
            }
            val due = notebook.addQuestions(2, math)
            notebook.clock.advanceDays(2)
            val notDue = notebook.addQuestions(tags = math).single()
            notebook.addQuestions(tags = AiTags(Subject.SCIENCE))
            assertEquals(4, exams.observeAvailableCount(Subject.MATH).first())

            val three = checkNotNull(exams.start(Subject.MATH, 3, 600))
            assertEquals((due + notDue).toSet(), three.items.map { it.questionId }.toSet())
            assertEquals(
                due.toSet(),
                three.ordered
                    .take(2)
                    .map { it.questionId }
                    .toSet(),
            )
        }

    @Test
    fun theExamSurvivesARestartAndAppliesResultsOnce() =
        runBlocking {
            val ids = notebook.addQuestions(3, math)
            val exam = checkNotNull(exams.start(Subject.MATH, 10, 600)).exam
            assertEquals(3, exam.questionCount)
            assertEquals(exam.id, exams.start(Subject.MATH, 1, 60)?.exam?.id)

            val restarted =
                DataContainer(
                    notebook.database,
                    notebook.files,
                    notebook.preferences,
                    ReversingCipher,
                    notebook.clock,
                    notebook.boot,
                )
            assertEquals(
                exam.endsAt,
                restarted.exams
                    .observeActive()
                    .first()
                    ?.exam
                    ?.endsAt,
            )
            restarted.exams.mark(exam.id, 0, true)
            assertNull(
                "süre sürerken işaretlenmez",
                restarted.exams
                    .observe(exam.id)
                    .first()
                    ?.ordered
                    ?.first()
                    ?.solved,
            )

            notebook.boot.elapsed += 601_000
            restarted.exams.expire()
            assertEquals(
                ExamState.MARKING,
                restarted.exams
                    .observeActive()
                    .first()
                    ?.exam
                    ?.state,
            )
            restarted.exams.mark(exam.id, 0, true)
            restarted.exams.mark(exam.id, 1, false)
            restarted.exams.finish(exam.id)
            restarted.exams.finish(exam.id)

            assertNull(exams.observeActive().first())
            assertEquals(2, notebook.count("reviews"))
            assertEquals(ids.size, notebook.count("exam_items"))
            val first = checkNotNull(exams.observe(exam.id).first()).ordered.first()
            assertEquals(1, row(first.questionId).streak)
        }

    @Test
    fun finishingEarlyNeedsStopAndEmptySubjectsGiveNoExam() =
        runBlocking {
            assertNull(exams.start(Subject.ENGLISH, 5, 60))
            assertThrows(IllegalArgumentException::class.java) { runBlocking { exams.start(Subject.MATH, 0, 60) } }
            notebook.addQuestions(tags = math)
            val id = checkNotNull(exams.start(Subject.MATH, 1, 60)).exam.id

            exams.finish(id)
            assertEquals(
                ExamState.RUNNING,
                exams
                    .observe(id)
                    .first()
                    ?.exam
                    ?.state,
            )
            exams.stop(id)
            exams.finish(id)
            assertEquals(
                ExamState.DONE,
                exams
                    .observe(id)
                    .first()
                    ?.exam
                    ?.state,
            )
        }
}
