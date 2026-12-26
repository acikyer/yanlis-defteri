package com.yanlisdefteri.app.exam

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.yanlisdefteri.app.testing.TEST_NOW
import com.yanlisdefteri.app.testing.testDirectory
import com.yanlisdefteri.core.model.Subject
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.io.IOException

@RunWith(AndroidJUnit4::class)
class ExamStoreTest {
    private val directory = testDirectory("store")
    private val file = File(directory, "exam-session.json")
    private val session =
        ExamSession("e", Subject.SCIENCE, listOf(5, 9), TEST_NOW, 6, 1, mapOf(5L to true), ExamPhase.MARKING, true)

    @Test
    fun savedSessionSurvivesNewStoreAndClearRemovesIt() =
        runTest {
            ExamStore(directory).save(session)

            assertEquals(session, ExamStore(directory).load())

            ExamStore(directory).clear()
            assertNull(ExamStore(directory).load())
        }

    @Test
    fun brokenAndInvalidFilesAreDeleted() =
        runTest {
            val invalid =
                listOf(
                    "{bozuk",
                    "",
                    """{"examId":"e","subject":"ART","questionIds":[1],"startedAtMillis":1,"durationMinutes":3}""",
                    """{"examId":"e","subject":"MATH","questionIds":[],"startedAtMillis":1,"durationMinutes":3}""",
                    """{"examId":"e","subject":"MATH","questionIds":[1],"startedAtMillis":1,"durationMinutes":3,"position":4}""",
                )
            invalid.forEach { content ->
                file.writeText(content)

                assertNull(content, ExamStore(directory).load())
                assertFalse(content, file.exists())
            }
        }

    @Test
    fun failedWriteIsReported() {
        val blocked = File(directory, "dosya").apply { writeText("klasör değil") }

        assertThrows(IOException::class.java) { runTest { ExamStore(blocked).save(session) } }
    }

    @Test
    fun legacyBackupAloneIsRecovered() =
        runTest {
            ExamStore(directory).save(session)
            assertTrue(file.renameTo(File(directory, "exam-session.json.bak")))

            assertEquals(session, ExamStore(directory).load())
        }

    @Test
    fun unreadableFileIsReportedNotTreatedAsEmpty() {
        file.mkdirs()

        assertThrows(IOException::class.java) { runTest { ExamStore(directory).load() } }
    }
}
