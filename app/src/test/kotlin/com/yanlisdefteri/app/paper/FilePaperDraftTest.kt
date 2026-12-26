package com.yanlisdefteri.app.paper

import com.yanlisdefteri.app.testing.testDirectory
import com.yanlisdefteri.core.sheet.QuestionSize
import kotlinx.coroutines.Dispatchers
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.io.File

@RunWith(RobolectricTestRunner::class)
class FilePaperDraftTest {
    private val file = File(testDirectory(), "draft.txt")

    private fun open() = FilePaperDraft(file, Dispatchers.Unconfined)

    private fun FilePaperDraft.ids() = entries.value.map { it.questionId }

    @Test
    fun orderAndSizesSurviveANewProcess() {
        val draft = open()
        draft.add(listOf("1", "2", "3"))
        draft.add(listOf("2", "4", "4"))
        draft.move(0, 3)
        draft.setSize("3", QuestionSize.LARGE)
        draft.remove("2")

        val restored = open()

        assertEquals(listOf("3", "4", "1"), restored.ids())
        assertEquals(draft.entries.value, restored.entries.value)
        assertEquals(
            QuestionSize.LARGE,
            restored.entries.value
                .first()
                .size,
        )
    }

    @Test
    fun retainDropsTheRestAndBadMovesAreIgnored() {
        val draft = open()
        draft.add(listOf("1", "2", "3"))

        draft.move(0, 3)
        draft.move(-1, 0)
        draft.retain(setOf("3", "1"))

        assertEquals(listOf("1", "3"), open().ids())
    }

    @Test
    fun corruptFileStartsEmptyAndKeepsACopy() {
        file.writeBytes(byteArrayOf(0, 1, 2, 3))

        val draft = open()

        assertEquals(emptyList<String>(), draft.ids())
        assertTrue(File("${file.path}.corrupt").readBytes().contentEquals(byteArrayOf(0, 1, 2, 3)))
    }

    @Test
    fun readableLinesAreKeptFromAPartlyBrokenFile() {
        file.writeText("5 SMALL\nbozuk\n6 HUGE\n7 NORMAL\n")

        assertEquals(listOf("5", "7"), open().ids())
        assertTrue(File("${file.path}.corrupt").exists())
    }

    @Test
    fun failedWriteIsReportedAndClearsAfterSuccess() {
        val blocker = File(testDirectory(), "blocker").apply { writeText("x") }
        val broken = FilePaperDraft(File(blocker, "draft.txt"), Dispatchers.Unconfined)

        broken.add(listOf("1"))

        assertTrue(broken.saveFailed.value)
        assertEquals(listOf("1"), broken.ids())
        blocker.delete()
        broken.add(listOf("2"))
        assertFalse(broken.saveFailed.value)
    }

    @Test
    fun anyIdSurvivesTheLineFormat() {
        val ids = listOf("550e8400-e29b-41d4-a716-446655440000", "iki sözcük", "satır\nsonu %20 +")
        open().add(ids)

        assertEquals(ids, open().ids())
    }
}
