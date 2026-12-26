package com.yanlisdefteri.app.ui.exam

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.lifecycle.Lifecycle
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.yanlisdefteri.app.exam.ExamPhase
import com.yanlisdefteri.app.exam.ExamSession
import com.yanlisdefteri.app.exam.ExamStore
import com.yanlisdefteri.app.testing.FakeExamGateway
import com.yanlisdefteri.app.testing.InlineImages
import com.yanlisdefteri.app.testing.TEST_NOW
import com.yanlisdefteri.app.testing.TestClock
import com.yanlisdefteri.app.testing.examQuestions
import com.yanlisdefteri.app.testing.testDirectory
import com.yanlisdefteri.app.testing.testStore
import com.yanlisdefteri.app.ui.navigation.ExamRoute
import com.yanlisdefteri.app.ui.navigation.ExamSetupRoute
import com.yanlisdefteri.app.ui.navigation.HomeRoute
import com.yanlisdefteri.app.ui.theme.YanlisDefteriTheme
import com.yanlisdefteri.core.model.Subject
import kotlinx.coroutines.CompletableDeferred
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
    private lateinit var navController: NavHostController

    private fun open() =
        compose.setContent {
            InlineImages {
                YanlisDefteriTheme {
                    navController = rememberNavController()
                    NavHost(navController, startDestination = HomeRoute) {
                        composable<HomeRoute> {}
                        val close = {
                            closed++
                            navController.popBackStack<ExamSetupRoute>(inclusive = true)
                            Unit
                        }
                        examGraph(navController, gateway, store, clock, close, { saved++ })
                    }
                }
            }
        }.also {
            compose.runOnUiThread { navController.navigate(ExamSetupRoute) }
        }

    private fun inStack(entry: NavBackStackEntry): Boolean =
        entry.destination.hasRoute<ExamSetupRoute>() || entry.destination.hasRoute<ExamRoute>()

    private fun examDestinations() = compose.runOnIdle { navController.currentBackStack.value.count(::inStack) }

    private fun markAll() {
        compose.onNodeWithContentDescription("1. soru çözdüm").performClick()
        compose.onNodeWithContentDescription("2. soru çözemedim").performClick()
        compose.waitUntil(timeoutMillis = 5_000) {
            // İkinci yazma, ilkinin ana iş parçacığındaki dönüşünü bekler.
            drainMain()
            stored()?.marks?.size == 2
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
        markAll()
        compose.onNodeWithText("Sonucu kaydet").performClick()
        compose.waitUntil(timeoutMillis = 5_000) {
            drainMain()
            saved == 1
        }

        assertEquals(1, gateway.recorded.size)
        assertEquals(setOf(true, false), gateway.recorded.single().second.values.toSet())
        assertNull(stored())
        assertEquals(0, closed)
        assertEquals(0, examDestinations())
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

    @Test
    fun savingWhileInBackgroundLeavesOnceWhenResumed() {
        seed(ExamSession("e1", Subject.MATH, listOf(1, 2), TEST_NOW, 6, phase = ExamPhase.MARKING))
        val gate = CompletableDeferred<Unit>()
        gateway.recordGate = gate
        open()
        await("Deneme bitti")
        markAll()
        compose.onNodeWithText("Sonucu kaydet").performClick()

        compose.activityRule.scenario.moveToState(Lifecycle.State.STARTED)
        compose.runOnUiThread { gate.complete(Unit) }
        compose.waitUntil(timeoutMillis = 5_000) {
            drainMain()
            stored() == null
        }
        drainMain()
        assertEquals(0, saved)

        compose.activityRule.scenario.moveToState(Lifecycle.State.RESUMED)
        compose.waitUntil(timeoutMillis = 5_000) {
            drainMain()
            saved > 0
        }
        assertEquals(1, saved)
        assertEquals(0, examDestinations())
    }

    // IO'dan dönen iş ana kuyrukta, gezinme etkisi ise boşta beklenince işler.
    private fun drainMain() {
        InstrumentationRegistry.getInstrumentation().waitForIdleSync()
        compose.waitForIdle()
    }

    @Test
    fun doubleTapOnBackClosesOnce() {
        open()
        await("Defterde 2 var")
        compose.mainClock.autoAdvance = false

        compose.onNodeWithContentDescription("Geri").performClick()
        compose.onNodeWithContentDescription("Geri").performClick()
        compose.mainClock.autoAdvance = true
        compose.waitForIdle()

        assertEquals(1, closed)
    }

    @Test
    fun backOnRecordedExamLeavesWithoutPromisingToDiscard() {
        val marks = mapOf(1L to true, 2L to true)
        val session = ExamSession("e1", Subject.MATH, listOf(1, 2), TEST_NOW, 6, phase = ExamPhase.MARKING)
        seed(session.copy(marks = marks, recorded = true))
        open()
        await("Sonuç kaydedildi ama yarım deneme silinmedi. Yeniden dene.")

        back()
        compose.waitForIdle()

        compose.onNodeWithText("Denemeden çıkılsın mı?").assertDoesNotExist()
        assertEquals(1, closed)
        assertEquals(0, examDestinations())
        assertEquals("e1", stored()?.examId)
    }
}
