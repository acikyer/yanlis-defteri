package com.yanlisdefteri.data

import com.yanlisdefteri.data.question.Change
import com.yanlisdefteri.data.question.QuestionPatch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BulkEditTest : DataTest() {
    private val questions get() = notebook.data.questions

    @Test
    fun manyQuestionsAreTaggedAndDeletedAtOnce() =
        runBlocking {
            val ids = List(120) { notebook.addQuestions(10) }.flatten()
            // Test ortamındaki SQLite sınırı 999'dan büyük; kimlik listesi onu da aşacak kadar uzatılır.
            val selected = ids + List(40_000) { "yok-$it" }

            assertTrue(questions.update(selected, QuestionPatch(testName = Change("Test 1"))))
            assertEquals(List(1200) { "Test 1" }, questions.observeEntries().first().map { it.test })

            questions.delete(selected)

            assertTrue(questions.observeEntries().first().isEmpty())
            assertEquals(0, notebook.count("photos"))
        }
}
