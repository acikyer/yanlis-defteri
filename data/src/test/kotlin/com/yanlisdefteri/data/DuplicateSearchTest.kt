package com.yanlisdefteri.data

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class DuplicateSearchTest : DataTest() {
    private val questions get() = notebook.data.questions

    private suspend fun row(id: String) = checkNotNull(questions.get(id))

    private suspend fun draft() = notebook.addQuestions(saved = false).single()

    private suspend fun twinOf(
        id: String,
        similarity: (ByteArray, ByteArray) -> Double = { _, _ -> 1.0 },
    ) = questions.findSimilar(notebook.features(id), id, 0.9, similarity)?.question?.id

    @Test
    fun ofTwoDraftsOnlyTheLaterOneFindsATwin() =
        runBlocking {
            val first = draft()
            val second = draft()

            assertNull(twinOf(first))
            assertEquals(first, twinOf(second))
        }

    @Test
    fun questionsOfTheSamePhotoAreNotCandidates() =
        runBlocking {
            val drafts = notebook.addQuestions(2, saved = false)
            assertNull(twinOf(drafts[1]))
            questions.delete(drafts)

            val saved = notebook.addQuestions(2)
            assertNull(twinOf(saved[0]))
            assertNull(twinOf(saved[1]))
        }

    @Test
    fun aSavedTwinWinsOverAnEarlierAndCloserDraft() =
        runBlocking {
            notebook.addQuestions(saved = false)
            val target = draft()
            // Hedeften sonra eklenmiş olsa da kayıtlı soru adaydır.
            val saved = notebook.addQuestions().single()
            val savedHash = byteArrayOf(9)
            notebook.sql("UPDATE question_features SET features = x'09' WHERE questionId = '$saved'")

            val twin = twinOf(target) { _, other -> if (other.contentEquals(savedHash)) 0.9 else 1.0 }

            assertEquals(saved, twin)
        }

    @Test
    fun deletingTheTwinDraftRemovesTheMark() =
        runBlocking {
            val first = draft()
            val second = draft()
            questions.markDuplicate(second, first)

            questions.delete(listOf(first))

            assertNull(row(second).duplicateOfId)
        }

    @Test
    fun aTwinBeyondTheFirstReadChunkIsStillFound() =
        runBlocking {
            val ids = List(60) { notebook.addQuestions().single() }
            val target = draft()
            notebook.sql("UPDATE question_features SET features = x'09' WHERE questionId = '${ids.last()}'")

            val twin = twinOf(target) { _, other -> if (other.contentEquals(byteArrayOf(9))) 1.0 else 0.0 }

            assertEquals(ids.last(), twin)
        }
}
