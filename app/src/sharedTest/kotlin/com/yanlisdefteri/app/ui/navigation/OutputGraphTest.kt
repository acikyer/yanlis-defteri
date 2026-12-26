package com.yanlisdefteri.app.ui.navigation

import androidx.activity.compose.LocalActivityResultRegistryOwner
import androidx.activity.result.ActivityResultRegistry
import androidx.activity.result.ActivityResultRegistryOwner
import androidx.activity.result.contract.ActivityResultContract
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isSelectable
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import androidx.core.app.ActivityOptionsCompat
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavHostController
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.yanlisdefteri.app.scan.ScannedQuestion
import com.yanlisdefteri.app.scan.ScannedQuestions
import com.yanlisdefteri.app.testing.FakeHomeSource
import com.yanlisdefteri.app.testing.FakeNotebookSource
import com.yanlisdefteri.app.testing.FakeQuestions
import com.yanlisdefteri.app.testing.PaperFixture
import com.yanlisdefteri.app.testing.TEST_CLOCK
import com.yanlisdefteri.app.testing.fullSummary
import com.yanlisdefteri.app.testing.paperQuestion
import com.yanlisdefteri.app.ui.notebook.SynchronousImages
import com.yanlisdefteri.app.ui.theme.YanlisDefteriTheme
import com.yanlisdefteri.core.model.Subject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

private const val HOME_ACTION = "A4 hazırla"
private const val TEACHER_COUNT = "2 soru bekliyor"

private object NoScannedQuestions : ScannedQuestions {
    override suspend fun find(id: String): ScannedQuestion? = null

    override suspend fun record(
        id: String,
        solved: Boolean,
    ): Boolean = false
}

/** Karekod ekranı cihazda kamera izni penceresi açıp testi örtmesin. */
private object SilentResults : ActivityResultRegistryOwner {
    override val activityResultRegistry =
        object : ActivityResultRegistry() {
            override fun <I, O> onLaunch(
                requestCode: Int,
                contract: ActivityResultContract<I, O>,
                input: I,
                options: ActivityOptionsCompat?,
            ) = Unit
        }
}

/** Adlar [FakeNotebookSource] sorularıyla aynıdır ki defterden gelen satır tanınsın. */
private fun notebookPapers() =
    FakeQuestions(
        listOf(
            paperQuestion("1", "Olasılık"),
            paperQuestion("2", "Üçgenler"),
            paperQuestion("3", "Basınç", Subject.SCIENCE),
        ),
    )

@RunWith(AndroidJUnit4::class)
@Suppress("TooManyFunctions")
class OutputGraphTest {
    @get:Rule
    val compose = createComposeRule()

    private lateinit var controller: NavHostController
    private val fixture = PaperFixture(queued = listOf("2"), questions = notebookPapers())

    @Composable
    private fun App() {
        controller = rememberNavController()
        CompositionLocalProvider(LocalActivityResultRegistryOwner provides SilentResults) {
            YanlisDefteriTheme {
                SynchronousImages {
                    AppNavHost(FakeHomeSource(fullSummary), FakeNotebookSource(), TEST_CLOCK, navController = controller) {
                        outputGraph(it, fixture.dependencies, NoScannedQuestions, onPrint = {})
                        composable<QuestionInfoRoute> { Text("hedef:soru") }
                        composable<TopicsRoute> { Text("hedef:konular") }
                        composable<GalleryRoute> { Text("hedef:galeri") }
                    }
                }
            }
        }
    }

    private fun show() = compose.setContent { App() }

    private fun tab(label: String) = compose.onNode(hasText(label) and isSelectable()).performClick()

    private fun click(text: String) = compose.onNodeWithText(text).performClick()

    private fun tap(description: String) = compose.onNodeWithContentDescription(description).performClick()

    private fun shown(text: String) = compose.onNodeWithText(text).assertIsDisplayed()

    private fun openScanFromHome() {
        show()
        tap("Karekod oku")
        compose.onNodeWithContentDescription("Kapat").assertIsDisplayed()
    }

    private fun assertOnlyHomeRemains() {
        shown(HOME_ACTION)
        compose.runOnIdle {
            assertTrue(controller.currentBackStackEntry?.destination?.hasRoute<HomeRoute>() == true)
            assertEquals(null, controller.previousBackStackEntry)
        }
    }

    private fun addFromNotebook() {
        show()
        tab("A4")
        shown("1 soru seçili")
        compose.onNodeWithText("Soru ekle").performScrollTo().performClick()
        click("Sık liste")
        tap("Basınç seç")
        tap("Üçgenler seç")
        tap("Olasılık seç")
        click("A4 yap")
        compose.waitForIdle()
    }

    private fun assertDraftShown(vararg names: String) {
        shown("${names.size} soru seçili")
        val tops =
            names.map {
                compose
                    .onNodeWithContentDescription("$it, çıkar")
                    .fetchSemanticsNode()
                    .positionInRoot.y
            }
        assertEquals(tops.sorted(), tops)
    }

    @Test
    fun closingTheScannerReturnsHome() {
        openScanFromHome()

        tap("Kapat")

        assertOnlyHomeRemains()
    }

    @Test
    fun doubleTapOnCloseKeepsHomeOnTheStack() {
        openScanFromHome()

        compose.onNodeWithContentDescription("Kapat").performSemanticsAction(SemanticsActions.OnClick) { close ->
            close()
            close()
        }

        assertOnlyHomeRemains()
    }

    @Test
    fun teacherListPreviewsExactlyItsQuestionsAndKeepsTheDraft() {
        show()
        tab("Defter")
        tap("Öğretmene sor listesi")
        shown(TEACHER_COUNT)

        click("2 soruyu PDF yapıp gönder")
        compose.waitForIdle()

        compose.onNodeWithText("Önizleme").assertIsDisplayed()
        compose.runOnIdle {
            assertEquals(listOf("1", "3"), controller.currentBackStackEntry?.toRoute<PaperPreviewRoute>()?.questionIds)
        }
        assertEquals(
            listOf("1", "3"),
            fixture.maker.requests
                .single()
                .items
                .map { it.question.id },
        )

        tap("Geri")

        shown(TEACHER_COUNT)
        assertEquals(listOf("2"), fixture.queuedIds())
    }

    @Test
    fun notebookSelectionIsAppendedOnceAfterTheExistingDraft() {
        addFromNotebook()

        assertEquals(listOf("2", "3", "1"), fixture.queuedIds())
        assertDraftShown("Üçgenler", "Basınç", "Olasılık")
    }

    @Test
    fun recreationDoesNotAddTheNotebookSelectionAgain() {
        val restoration = StateRestorationTester(compose)
        restoration.setContent { App() }
        tab("A4")
        compose.onNodeWithText("Soru ekle").performScrollTo().performClick()
        click("Sık liste")
        tap("Basınç seç")
        tap("Olasılık seç")
        click("A4 yap")
        compose.waitForIdle()
        tap("Basınç, çıkar")

        restoration.emulateSavedInstanceStateRestore()
        compose.waitForIdle()

        assertEquals(listOf("2", "1"), fixture.queuedIds())
        assertDraftShown("Üçgenler", "Olasılık")
    }

    @Test
    fun a4TabShowsTheSameDraftAgain() {
        addFromNotebook()
        tap("Basınç, çıkar")

        tab("Ana ekran")
        tab("A4")

        assertEquals(listOf("2", "1"), fixture.queuedIds())
        assertDraftShown("Üçgenler", "Olasılık")
    }
}
