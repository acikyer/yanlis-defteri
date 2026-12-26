package com.yanlisdefteri.app.ui.exam

import androidx.activity.ComponentActivity
import androidx.compose.material3.Text
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.lifecycle.Lifecycle
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavHostController
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.yanlisdefteri.app.testing.ExamScenario
import com.yanlisdefteri.app.testing.InlineImages
import com.yanlisdefteri.app.testing.flakySource
import com.yanlisdefteri.app.ui.home.DataHomeSource
import com.yanlisdefteri.app.ui.navigation.AppNavHost
import com.yanlisdefteri.app.ui.navigation.ExamRoute
import com.yanlisdefteri.app.ui.navigation.ExamSetupRoute
import com.yanlisdefteri.app.ui.navigation.TopicsRoute
import com.yanlisdefteri.app.ui.notebook.DataNotebookSource
import com.yanlisdefteri.app.ui.theme.YanlisDefteriTheme
import kotlinx.coroutines.CompletableDeferred
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

private const val WAIT_MS = 10_000L
private const val SETTLE_ROUNDS = 20

/** Ana ekran, gerçek depo ve uygulamadaki deneme bağlaması; konu haritasını test kaydeder. */
@RunWith(AndroidJUnit4::class)
@Suppress("TooManyFunctions")
class ExamFlowTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private val scenario = ExamScenario()
    private val source = flakySource(scenario.source, scenario.flaky)
    private lateinit var navController: NavHostController

    private fun open() {
        val stored = scenario.stored
        val home = DataHomeSource(stored.data, stored.curriculum, stored.clock)
        val notebook = DataNotebookSource(stored.data, stored.curriculum)
        compose.setContent {
            InlineImages {
                YanlisDefteriTheme {
                    navController = rememberNavController()
                    AppNavHost(home, notebook, stored.clock, navController = navController) {
                        appExamGraph(it, source)
                        composable<TopicsRoute> { Text("Konu haritası ekranı") }
                    }
                }
            }
        }
    }

    // Room'dan dönen iş ana kuyrukta, gezinme etkisi ise boşta beklenince işler.
    private fun drainMain() {
        InstrumentationRegistry.getInstrumentation().waitForIdleSync()
        compose.waitForIdle()
    }

    private fun waitUntil(condition: () -> Boolean) =
        compose.waitUntil(timeoutMillis = WAIT_MS) {
            drainMain()
            condition()
        }

    private fun await(text: String) = waitUntil { compose.onAllNodes(hasText(text)).fetchSemanticsNodes().isNotEmpty() }

    private fun back() = compose.runOnUiThread { compose.activity.onBackPressedDispatcher.onBackPressed() }

    private fun inExam(entry: NavBackStackEntry): Boolean =
        entry.destination.hasRoute<ExamSetupRoute>() || entry.destination.hasRoute<ExamRoute>()

    private fun examDestinations() = compose.runOnIdle { navController.currentBackStack.value.count(::inExam) }

    private fun openSetupFromHome() {
        open()
        await("Süreli deneme")
        compose.onNodeWithText("Süreli deneme").performScrollTo().performClick()
        await("Denemeyi başlat")
    }

    private fun startFromHome() {
        openSetupFromHome()
        await("Defterde 2 var")
        compose.onNodeWithText("Denemeyi başlat").performClick()
        await("Matematik denemesi")
    }

    private fun finishEarly() {
        compose.onNodeWithText("Bitir").performClick()
        compose.onNodeWithText("Denemeyi bitir").performClick()
        await("Deneme bitti")
    }

    private fun markAll() {
        compose.onNodeWithContentDescription("1. soru çözdüm").performClick()
        compose.onNodeWithContentDescription("2. soru çözemedim").performClick()
        waitUntil { scenario.active()?.items?.all { it.solved != null } == true }
    }

    @Test
    fun homeRowOpensSetupWithoutBottomBarAndBackReturnsHome() {
        scenario.questions(2)
        openSetupFromHome()
        compose.onNodeWithContentDescription("Soru ekle").assertDoesNotExist()

        compose.onNodeWithContentDescription("Geri").performClick()

        await("Süreli deneme")
        compose.onNodeWithContentDescription("Soru ekle").assertIsDisplayed()
        assertEquals(0, examDestinations())
    }

    @Test
    fun setsUpSolvesMarksSavesAndOpensTopics() {
        val ids = scenario.questions(2)
        val before = ids.map { scenario.question(it).nextDueDay }
        startFromHome()
        scenario.passSeconds(3 * 86_400L)
        await("Süre bitti")

        compose.onNodeWithText("Sonucu kaydet").performClick()
        await("2 soru işaretlenmedi.")
        markAll()
        compose.onNodeWithText("Sonucu kaydet").performClick()
        await("Konu haritası ekranı")

        assertNull(scenario.active())
        assertEquals(2, scenario.reviewCount())
        assertEquals(setOf(0, 1), ids.map { scenario.question(it).streak }.toSet())
        assertEquals(2, ids.map { scenario.question(it).nextDueDay }.zip(before).count { it.first != it.second })
        assertEquals(0, examDestinations())
        back()
        await("Süreli deneme")
    }

    @Test
    fun backAsksAndQuitLeavesReviewDaysAlone() {
        val ids = scenario.questions(2)
        val before = ids.map { scenario.question(it) }
        startFromHome()
        finishEarly()
        markAll()

        back()
        await("Denemeden çıkılsın mı?")
        compose.onNodeWithText("Sonuç kaydedilmez, soruların tekrar günü değişmez.").assertIsDisplayed()
        compose.onNodeWithText("Devam et").performClick()
        compose.onNodeWithText("Deneme bitti").assertIsDisplayed()
        back()
        await("Kaydetmeden çık")
        compose.onNodeWithText("Kaydetmeden çık").performClick()
        await("Denemeyi başlat")

        assertNull(scenario.active())
        assertEquals(before, ids.map { scenario.question(it) })
    }

    @Test
    fun pendingExamOpensDirectlyFromHome() {
        scenario.start(count = 2, minutes = 6)
        scenario.passSeconds(6 * 60)
        open()
        await("Süreli deneme")

        compose.onNodeWithText("Süreli deneme").performScrollTo().performClick()

        await("Süre bitti")
        back()
        await("Denemeden çıkılsın mı?")
    }

    @Test
    fun examWhoseQuestionsWereDeletedIsClosedWithMessage() {
        val exam = scenario.start(count = 2, minutes = 6)
        scenario.questions(1)
        scenario.delete(*exam.items.map { it.questionId }.toTypedArray())
        open()
        await("Süreli deneme")

        compose.onNodeWithText("Süreli deneme").performScrollTo().performClick()
        await("Bu denemedeki soruların hepsi silinmiş.")

        assertNull(scenario.active())
        compose.onNodeWithContentDescription("Geri").performClick()
        await("Denemeyi başlat")
    }

    @Test
    fun loadFailureCanRetryWithoutClosingTheExam() {
        val exam = scenario.start(count = 2, minutes = 6)
        scenario.flaky.observeBroken = true
        open()
        await("Süreli deneme")
        compose.onNodeWithText("Süreli deneme").performScrollTo().performClick()
        await("Deneme açılamadı.")

        scenario.flaky.observeBroken = false
        compose.onNodeWithText("Yeniden dene").performClick()

        await("Matematik denemesi")
        assertEquals(exam.exam.id, scenario.active()?.exam?.id)
    }

    @Test
    fun savingWhileInBackgroundLeavesOnceWhenResumed() {
        scenario.questions(2)
        startFromHome()
        finishEarly()
        markAll()
        val gate = CompletableDeferred<Unit>()
        scenario.flaky.finishGate = gate
        compose.onNodeWithText("Sonucu kaydet").performClick()

        compose.activityRule.scenario.moveToState(Lifecycle.State.STARTED)
        compose.runOnUiThread { gate.complete(Unit) }
        // compose.waitForIdle STARTED iken ana iş parçacığını kilitler; kuyruk elle ve kare kare işletilir.
        var settled = 0
        val deadline = System.currentTimeMillis() + WAIT_MS
        while (settled < SETTLE_ROUNDS) {
            check(System.currentTimeMillis() < deadline) { "Deneme kapanmadı" }
            InstrumentationRegistry.getInstrumentation().waitForIdleSync()
            compose.mainClock.advanceTimeByFrame()
            if (scenario.active() == null) settled++
            Thread.sleep(10)
        }
        compose.runOnUiThread { assertTrue(navController.currentDestination?.hasRoute<ExamRoute>() == true) }

        compose.activityRule.scenario.moveToState(Lifecycle.State.RESUMED)
        await("Konu haritası ekranı")
        assertEquals(0, examDestinations())
    }
}
