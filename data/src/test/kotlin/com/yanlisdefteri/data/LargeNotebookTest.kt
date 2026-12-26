package com.yanlisdefteri.data

import com.yanlisdefteri.core.model.Subject
import com.yanlisdefteri.data.question.AiTags
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import kotlin.system.measureTimeMillis

class LargeNotebookTest : DataTest() {
    @Test
    fun fiveHundredQuestionsStayQuickToQuery() =
        runBlocking {
            repeat(50) { notebook.addQuestions(10, AiTags(Subject.MATH)) }

            val millis =
                measureTimeMillis {
                    assertEquals(
                        500,
                        notebook.data.questions
                            .observeEntries()
                            .first()
                            .size,
                    )
                    assertEquals(
                        500,
                        notebook.data.reviews
                            .observeDue(LocalDate.of(2027, 1, 1))
                            .first()
                            .size,
                    )
                    assertEquals(
                        500,
                        notebook.data.exams
                            .observeAvailableCount(Subject.MATH)
                            .first(),
                    )
                    assertEquals(
                        20,
                        notebook.data.exams
                            .start(Subject.MATH, 20, 60)
                            ?.items
                            ?.size,
                    )
                    assertEquals(
                        10,
                        notebook.data.photoQueue
                            .observeCurrent()
                            .first()
                            ?.questions,
                    )
                }

            assertTrue("sorgular $millis ms sürdü", millis < 3000)
        }
}
