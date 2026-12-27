package com.yanlisdefteri.app.review

import androidx.activity.ComponentActivity
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.lifecycle.ViewModelProvider
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavHostController
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.yanlisdefteri.app.exam.ExamViewModel
import com.yanlisdefteri.app.review.reminder.ReviewDependencies
import com.yanlisdefteri.app.testing.ExamScenario
import com.yanlisdefteri.app.testing.InlineImages
import com.yanlisdefteri.app.ui.exam.appExamGraph
import com.yanlisdefteri.app.ui.home.DataHomeSource
import com.yanlisdefteri.app.ui.navigation.AppNavHost
import com.yanlisdefteri.app.ui.navigation.CameraRoute
import com.yanlisdefteri.app.ui.navigation.CardReviewRoute
import com.yanlisdefteri.app.ui.navigation.ExamRoute
import com.yanlisdefteri.app.ui.navigation.GalleryRoute
import com.yanlisdefteri.app.ui.navigation.HomeRoute
import com.yanlisdefteri.app.ui.navigation.ReviewSettingsRoute
import com.yanlisdefteri.app.ui.notebook.DataNotebookSource
import com.yanlisdefteri.app.ui.theme.YanlisDefteriTheme
import com.yanlisdefteri.core.model.Subject
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

private const val WAIT_MS = 10_000L

/** Uygulama açıkken bildirime dokunmak bulunulan ekranı ve altındakileri yerinde bırakır. */
@RunWith(AndroidJUnit4::class)
class NotificationNavigationTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private val scenario = ExamScenario()
    private val stored = scenario.stored
    private val dependencies =
        object : ReviewDependencies {
            override val reviewGateway = DataReviewGateway(stored.data, stored.curriculum, stored.clock, "Konu seçilmedi")
            override val reviewSettingsGateway = DataReviewSettingsGateway(stored.data.settings)
        }
    private lateinit var navController: NavHostController
    private var requested by mutableStateOf(false)

    private fun open() {
        scenario.questions(3)
        scenario.passSeconds(86_400)
        val home = DataHomeSource(stored.data, stored.curriculum, stored.clock)
        val notebook = DataNotebookSource(stored.data, stored.curriculum)
        compose.setContent {
            val context = LocalContext.current
            InlineImages {
                YanlisDefteriTheme {
                    navController = rememberNavController()
                    AppNavHost(home, notebook, stored.clock, navController = navController) { controller ->
                        dataReviewGraph(
                            context,
                            dependencies,
                            stored.clock,
                            { controller.popBackStack<HomeRoute>(inclusive = false) },
                        ) { controller.popBackStack() }
                        appExamGraph(controller, scenario.source)
                        composable<GalleryRoute> { Text("Seçim sürüyor") }
                        composable<CameraRoute> { Text("Kamera açık") }
                    }
                    OpenReviewEffect(navController, requested) { requested = false }
                }
            }
        }
    }

    private fun await(text: String) =
        compose.waitUntil(WAIT_MS) {
            InstrumentationRegistry.getInstrumentation().waitForIdleSync()
            compose.onAllNodes(hasText(text)).fetchSemanticsNodes().isNotEmpty()
        }

    private fun tapNotification() {
        compose.runOnIdle { requested = true }
        await("1 / 3")
    }

    private fun close() = compose.onNodeWithContentDescription("Kapat").performClick()

    private inline fun <reified T : Any> destinations() =
        compose.runOnIdle { navController.currentBackStack.value.count { it.destination.hasRoute<T>() } }

    private fun openExamAtThirdQuestion() {
        runBlocking { checkNotNull(scenario.exams.start(Subject.MATH, 3, 540)) }
        await("Süreli deneme")
        compose.onNodeWithText("Süreli deneme").performScrollTo().performClick()
        await("Matematik denemesi")
        compose.onNodeWithContentDescription("3. soru").performClick()
        await("Soru 3")
    }

    private fun examModel(): ExamViewModel =
        compose.runOnIdle { ViewModelProvider(navController.getBackStackEntry<ExamRoute>())[ExamViewModel::class.java] }

    @Test
    fun closingReturnsToTheSameExamQuestionAndViewModel() {
        open()
        openExamAtThirdQuestion()
        val before = examModel()

        tapNotification()
        close()

        await("Soru 3")
        assertSame(before, examModel())
        assertEquals(1, destinations<ExamRoute>())
        assertEquals(0, destinations<CardReviewRoute>())
    }

    @Test
    fun homeButtonOnTheCardScreenStillGoesHome() {
        open()
        openExamAtThirdQuestion()
        tapNotification()
        repeat(3) { index ->
            await("${index + 1} / 3")
            compose.onNodeWithText("Çözdüm").performClick()
        }
        await("Ana ekrana dön")

        compose.onNodeWithText("Ana ekrana dön").performClick()

        await("Süreli deneme")
        assertEquals(0, destinations<ExamRoute>())
    }

    @Test
    fun closingReturnsToTheSettingsScreenAndACoveredCardSessionIsReused() {
        open()
        await("Süreli deneme")
        compose.runOnIdle { navController.navigate(ReviewSettingsRoute) }
        await("Tekrar hedefi")

        tapNotification()
        close()
        await("Tekrar hedefi")

        tapNotification()
        compose.runOnIdle { navController.navigate(ReviewSettingsRoute) }
        await("Tekrar hedefi")
        tapNotification()

        assertEquals(1, destinations<CardReviewRoute>())
        close()
        await("Tekrar hedefi")
        assertTrue(compose.runOnIdle { navController.currentDestination?.hasRoute<ReviewSettingsRoute>() == true })
    }

    @Test
    fun unsavedPhotoSelectionOverACardSessionIsKept() {
        open()
        await("Süreli deneme")
        tapNotification()
        compose.runOnIdle { navController.navigate(GalleryRoute) }
        await("Seçim sürüyor")

        tapNotification()

        assertEquals(1, destinations<GalleryRoute>())
        close()
        await("Seçim sürüyor")
    }

    @Test
    fun unsavedPhotoSelectionCoveredByTheCameraIsKept() {
        open()
        await("Süreli deneme")
        tapNotification()
        compose.runOnIdle { navController.navigate(GalleryRoute) }
        await("Seçim sürüyor")
        compose.runOnIdle { navController.navigate(CameraRoute()) }
        await("Kamera açık")

        tapNotification()

        assertEquals(1, destinations<GalleryRoute>())
        close()
        await("Kamera açık")
    }
}
