package com.yanlisdefteri.data

import com.yanlisdefteri.core.edit.EditRecipe
import com.yanlisdefteri.core.model.RetakeReason
import com.yanlisdefteri.data.book.BookSave
import com.yanlisdefteri.data.db.Converters
import com.yanlisdefteri.data.question.Change
import com.yanlisdefteri.data.question.QuestionPatch
import com.yanlisdefteri.data.settings.AesGcmKeyCipher
import com.yanlisdefteri.data.settings.ThemeMode
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException
import java.security.ProviderException

class ConsistencyTest : DataTest() {
    private val questions get() = notebook.data.questions
    private val books get() = notebook.data.books

    private suspend fun row(id: String) = checkNotNull(questions.get(id))

    private suspend fun book(name: String) = (books.add(name, null) as BookSave.Saved).book

    private suspend fun rename(
        id: String,
        name: String,
    ) = questions.update(listOf(id), QuestionPatch(testName = Change(name)))

    @Test
    fun aHandEditKeepsTheForcedLowQualityMark() =
        runBlocking {
            val queue = notebook.data.photoQueue
            val photo = queue.enqueue(listOf(notebook.newPhoto())).single()
            queue.claimNext()
            queue.markRetake(photo, RetakeReason.Blurry)
            queue.forceKeep(photo)
            queue.claimNext()
            val id = queue.complete(photo, listOf(notebook.newQuestion())).single()

            assertTrue(questions.replaceImage(id, notebook.image()))
            assertTrue(row(id).lowQuality)
        }

    @Test
    fun deletingABookForgetsItAndLaterWritesAreRefused() =
        runBlocking {
            val id = notebook.addQuestions().single()
            val gone = book("Kitap")
            notebook.data.settings.updatePreferences { it.copy(lastBookId = gone.id) }
            books.delete(gone.id)

            assertNull(
                notebook.data.settings.settings
                    .first()
                    .preferences.lastBookId,
            )
            assertFalse(questions.update(listOf(id), QuestionPatch(bookId = Change(gone.id), testName = Change("1"))))
            assertNull(row(id).bookId)
            assertNull(row(id).testName)
        }

    @Test
    fun aDuplicateNeedsBothQuestions() =
        runBlocking {
            val (first, second) = notebook.addQuestions(2)
            questions.delete(listOf(second))

            assertFalse(questions.markDuplicate(first, second))
            assertFalse(questions.markDuplicate(second, first))
            assertNull(row(first).duplicateOfId)
        }

    @Test
    fun testNamesConvergeInsideOneBook() =
        runBlocking {
            val (first, second, third) = notebook.addQuestions(3)
            rename(first, "Deneme 3")
            rename(second, "  DENEME   3")
            rename(third, "test  62")
            assertEquals("Deneme 3", row(second).testName)
            assertEquals("Test 62", row(third).testName)

            val other = book("Başka")
            questions.update(listOf(third), QuestionPatch(bookId = Change(other.id), testName = Change("deneme 3")))
            assertEquals("deneme 3", row(third).testName)
            questions.update(listOf(third), QuestionPatch(bookId = Change(null)))
            assertEquals("Deneme 3", row(third).testName)
        }

    @Test
    fun recipesAreStoredWithTheirDefaults() {
        val text = Converters().recipeToText(EditRecipe())

        assertTrue(text, text.contains("\"shadow\":70") && text.contains("\"erasePen\":true"))
    }

    @Test
    fun keystoreFailuresReadAsNoKey() {
        assertNull(AesGcmKeyCipher(discard = {}, key = { throw ProviderException("bozuk") }).decrypt("BGFiY2RlZmdoaWo="))
        assertNull(AesGcmKeyCipher(discard = {}, key = { throw IOException("okunamadı") }).decrypt("BGFiY2RlZmdoaWo="))
    }

    @Test
    fun theThemeFollowsTheSystemUntilChosen() =
        runBlocking {
            val settings = notebook.data.settings

            suspend fun theme() =
                settings.settings
                    .first()
                    .preferences.themeMode
            assertEquals(ThemeMode.SYSTEM, theme())
            settings.updatePreferences { it.copy(themeMode = ThemeMode.DARK) }
            assertEquals(ThemeMode.DARK, theme())
        }
}
