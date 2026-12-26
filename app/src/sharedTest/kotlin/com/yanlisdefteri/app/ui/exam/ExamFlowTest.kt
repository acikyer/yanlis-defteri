package com.yanlisdefteri.app.ui.exam

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.navigation.compose.NavHost
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.navigation.compose.rememberNavController
import com.yanlisdefteri.app.ui.navigation.ExamSetupRoute
import com.yanlisdefteri.app.exam.ExamPhase
import com.yanlisdefteri.app.exam.ExamSession
import com.yanlisdefteri.app.exam.ExamStore
import com.yanlisdefteri.app.testing.FakeExamGateway
import com.yanlisdefteri.app.testing.TEST_NOW
import com.yanlisdefteri.app.testing.TestClock
import com.yanlisdefteri.app.testing.examQuestions
import com.yanlisdefteri.app.testing.testDirectory
import com.yanlisdefteri.app.testing.testStore
import com.yanlisdefteri.app.ui.theme.YanlisDefteriTheme
import com.yanlisdefteri.core.model.Subject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

@RunWith(AndroidJUnit4::class)
@Suppress("TooManyFunctions")
class ExamFlowTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private val gateway = FakeExamGateway(mapOf(Subject.MATH to examQuestions(2)))
    private val directory = testDirectory("akis")
    private val store = testStore(directory)
    private val clock = TestClock()
    private var closed = 0
    private var saved = 0

    private fun open() =
        compose.setContent {
            YanlisDefteriTheme {
                val navController = rememberNavController()
                NavHost(navController, startDestination = ExamSetupRoute) {
                    examGraph(navController, gateway, store, clock, { closed++ }, { saved++ })
                }
            }
        }

    private fun await(text: String) =
        compose.waitUntil(timeoutMillis = 5_000) { compose.onAllNodes(hasText(text)).fetchSemanticsNodes().isNotEmpty() }

    private fun back() = compose.runOnUiThread { compose.activity.onBackPressedDispatcher.onBackPressed() }

    // Ayrı ve çağıran iş parçacığında: uygulamanın kilidini beklemek ya da yerel kitaplığı IO'da yüklemek testi düşürür.
    private val probe = ExamStore(directory, Dispatchers.Unconfined)

    private fun stored(): ExamSession? = runBlocking { probe.load() }

    private fun seed(session: ExamSession) = runBlocking { probe.save(session) }

    private fun start() {
        open()
        await("Defterde 2 var")
        compose.onNodeWithText("Denemeyi başlat").performClick()
        await("Matematik denemesi")
    }

    @Test
    fun solvesMarksAndSavesOnce() {
        start()
        compose.onNodeWithText("Bitir").performClick()
        compose.onNodeWithText("Denemeyi bitir").performClick()
        await("Deneme bitti")

        compose.onNodeWithText("Sonucu kaydet").performClick()
        await("2 soru işaretlenmedi.")
        compose.onNodeWithContentDescription("1. soru çözdüm").performClick()
        compose.onNodeWithContentDescription("2. soru çözemedim").performClick()
        compose.waitUntil(timeoutMillis = 5_000) { stored()?.marks?.size == 2 }
        compose.onNodeWithText("Sonucu kaydet").performClick()
        compose.waitUntil(timeoutMillis = 5_000) {
            // Kayıt sonrası gezinme bir etkiden gelir; bekleyen etkiler yalnız boşta beklerken işler.
            compose.waitForIdle()
            saved == 1
        }

        assertEquals(1, gateway.recorded.size)
        assertEquals(setOf(true, false), gateway.recorded.single().second.values.toSet())
        assertNull(stored())
        assertEquals(0, closed)
    }

    @Test
    fun backAsksAndQuitDeletesExam() {
        start()

        back()
        await("Denemeden çıkılsın mı?")
        compose.onNodeWithText("Sonuç kaydedilmez, soruların tekrar günü değişmez.").assertIsDisplayed()
        compose.onNodeWithText("Devam et").performClick()
        compose.onNodeWithText("Matematik denemesi").assertIsDisplayed()

        back()
        await("Kaydetmeden çık")
        compose.onNodeWithText("Kaydetmeden çık").performClick()
        await("Denemeyi başlat")

        assertNull(stored())
        assertEquals(0, gateway.recorded.size)
    }

    @Test
    fun pendingExamOpensDirectlyInMarkingAndBackAsksThereToo() {
        seed(ExamSession("e1", Subject.MATH, listOf(1, 2), TEST_NOW, 6, phase = ExamPhase.MARKING, timeUp = true))
        open()
        await("Süre bitti")

        back()
        await("Denemeden çıkılsın mı?")
    }

    @Test
    fun expiredSolvingExamOpensInMarking() {
        seed(ExamSession("e1", Subject.MATH, listOf(1, 2), TEST_NOW, 6))
        clock.advanceSeconds(6 * 60)

        open()

        await("Süre bitti")
    }

    @Test
    fun brokenFileReturnsToSetup() {
        val file = File(directory, "exam-session.json").apply { writeText("{bozuk") }

        open()

        await("Defterde 2 var")
        compose.waitUntil(timeoutMillis = 5_000) { !file.exists() }
    }

    @Test
    fun examWithOnlyDeletedQuestionsIsClosedWithMessage() {
        seed(ExamSession("e1", Subject.MATH, listOf(8, 9), TEST_NOW, 6))

        open()
        await("Bu denemedeki soruların hepsi silinmiş.")
        assertNull(stored())
        compose.onNodeWithContentDescription("Geri").performClick()
        await("Denemeyi başlat")
        compose.onNode(hasContentDescription("Geri")).performClick()
        assertEquals(1, closed)
    }

    @Test
    fun loadFailureCanRetryOrLeaveWithoutDeleting() {
        seed(ExamSession("e1", Subject.MATH, listOf(1), TEST_NOW, 6))
        gateway.questionsFailure = java.io.IOException("okunamadı")
        open()
        await("Deneme açılamadı.")

        gateway.questionsFailure = null
        compose.onNodeWithText("Yeniden dene").performClick()
        await("Matematik denemesi")
        assertEquals("e1", stored()?.examId)
    }
}
