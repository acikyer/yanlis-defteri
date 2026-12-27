package com.yanlisdefteri.app.ui.navigation

import android.content.ActivityNotFoundException
import androidx.activity.ComponentActivity
import androidx.compose.material3.Text
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.yanlisdefteri.app.share.QuestionSharer
import com.yanlisdefteri.app.share.SharedQuestion
import com.yanlisdefteri.app.ui.edit.FakeEditGateway
import com.yanlisdefteri.app.ui.results.FakeResultsGateway
import com.yanlisdefteri.app.ui.results.ResultsSnapshot
import com.yanlisdefteri.app.ui.results.draft
import com.yanlisdefteri.app.ui.results.failed
import com.yanlisdefteri.app.ui.tagging.FakeTaggingGateway
import com.yanlisdefteri.app.ui.tagging.SolutionSource
import com.yanlisdefteri.app.ui.tagging.samplePhoto
import com.yanlisdefteri.app.ui.theme.YanlisDefteriTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.io.FileNotFoundException
import java.io.IOException

private const val HOME = "ana ekran"
private const val NOTEBOOK = "defter ekranı"
private const val CAMERA = "kamera ekranı"
private const val EDIT_IMAGE = "Görseli düzelt"

@Suppress("TooManyFunctions") // Her geçiş ayrı bir test.
@RunWith(AndroidJUnit4::class)
class CorrectionGraphTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private val edit = FakeEditGateway()
    private val tagging = FakeTaggingGateway()
    private val results = FakeResultsGateway(ResultsSnapshot(listOf(draft("2")), listOf(failed("9"))))
    private val shared = mutableListOf<SharedQuestion>()
    private var shareError: Exception? = null
    private var camera: CameraRoute? = null
    private lateinit var navController: NavHostController

    private fun start() {
        val sharer =
            QuestionSharer {
                shared += it
                shareError?.let { error -> throw error }
            }
        compose.setContent {
            YanlisDefteriTheme {
                navController = rememberNavController()
                NavHost(navController, startDestination = HomeRoute) {
                    composable<HomeRoute> { Text(HOME) }
                    composable<NotebookRoute> { Text(NOTEBOOK) }
                    composable<CameraRoute> {
                        camera = it.toRoute<CameraRoute>()
                        Text(CAMERA)
                    }
                    correctionGraph(navController, CorrectionDependencies(edit, tagging, results, sharer))
                }
            }
        }
    }

    private fun open(route: Any) {
        compose.runOnUiThread { navController.navigate(route) }
        compose.waitForIdle()
    }

    private fun tapText(text: String) {
        compose.onNodeWithText(text).performClick()
        compose.waitForIdle()
    }

    private fun tap(description: String) {
        compose.onNodeWithContentDescription(description).performClick()
        compose.waitForIdle()
    }

    private fun tapTwice(description: String) {
        val node = compose.onNodeWithContentDescription(description).fetchSemanticsNode()
        val click = checkNotNull(node.config[SemanticsActions.OnClick].action)
        compose.runOnUiThread {
            click()
            click()
        }
        compose.waitForIdle()
    }

    private fun back() {
        compose.runOnUiThread { compose.activity.onBackPressedDispatcher.onBackPressed() }
        compose.waitForIdle()
    }

    private fun openDraft() = tap("Soru 1, Üçgenler")

    private fun crop() {
        compose.onNodeWithText("Kırp").performScrollTo().performClick()
        compose.waitForIdle()
    }

    private fun cut() = tapText("3 soruyu ayrı ayrı kes")

    private fun assertScreen(text: String) {
        compose.onNodeWithText(text).assertExists()
    }

    private fun assertInfo() = assertScreen("Soru bilgisi")

    private fun assertResults() = assertScreen("1 soruyu deftere kaydet")

    @Test
    fun doneAfterResultsOpensInfoAndBackReturnsToResults() {
        start()
        open(ResultsRoute)
        openDraft()
        assertScreen("Düzeltme")

        tapText("Tamam")

        assertInfo()
        back()
        assertResults()
        back()
        assertScreen(HOME)
    }

    @Test
    fun imageTapEditsAndDoneReturnsToTheSameInfoWithDraftAndNewImage() {
        tagging.info.value = tagging.info.value?.copy(imagePath = samplePhoto("before"))
        start()
        open(NotebookRoute())
        open(QuestionInfoRoute("2"))
        tapText("Öğretmene sor")
        val button = SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Button)
        compose.onNodeWithContentDescription(EDIT_IMAGE).assert(button)

        tap(EDIT_IMAGE)
        assertScreen("Düzeltme")
        tagging.info.value = tagging.info.value?.copy(imagePath = samplePhoto("after"), lowQuality = true)
        tapText("Tamam")

        assertInfo()
        compose.onNodeWithText("Öğretmene sor").assertIsOn()
        assertScreen("Fotoğrafın kalitesi düşük.")
        back()
        tapText("Kaydetmeden çık")
        assertScreen(NOTEBOOK)
    }

    @Test
    fun secondEditFromInfoKeepsASingleInfoScreen() {
        start()
        open(ResultsRoute)
        openDraft()
        tapText("Tamam")

        tap(EDIT_IMAGE)
        tapText("Tamam")

        assertInfo()
        back()
        assertResults()
    }

    @Test
    fun backFromEditOpenedByImageReturnsToInfo() {
        start()
        open(QuestionInfoRoute("2"))

        tapTwice(EDIT_IMAGE)
        assertScreen("Düzeltme")
        back()

        assertInfo()
        back()
        assertScreen(HOME)
    }

    @Test
    fun cutFromResultsEditReturnsToResults() {
        start()
        open(ResultsRoute)
        openDraft()
        crop()

        cut()

        assertResults()
        back()
        assertScreen(HOME)
    }

    @Test
    fun cutFromInfoOpenedOverResultsReturnsToResults() {
        start()
        open(ResultsRoute)
        openDraft()
        tapText("Tamam")
        tap(EDIT_IMAGE)
        crop()

        cut()

        assertResults()
        back()
        assertScreen(HOME)
    }

    @Test
    fun cutWithoutResultsInStackReplacesEditAndCrop() {
        start()
        open(NotebookRoute())
        open(QuestionInfoRoute("2"))
        tap(EDIT_IMAGE)
        crop()

        cut()

        assertResults()
        back()
        assertInfo()
        back()
        assertScreen(NOTEBOOK)
    }

    @Test
    fun manualSplitFromResultsReturnsToResults() {
        start()
        open(ResultsRoute)
        tapText("Soruları elle ayır")
        assertScreen("Soruları ayır")

        cut()

        assertResults()
        assertEquals(1, edit.splits.size)
        back()
        assertScreen(HOME)
    }

    @Test
    fun retakeOpensCameraForThatPhoto() {
        start()
        open(ResultsRoute)

        tapText("Yeniden çek")

        assertScreen(CAMERA)
        assertEquals(CameraRoute(retakePhotoId = "9"), camera)
        back()
        assertResults()
    }

    @Test
    fun solutionPhotoUsesSingleShotCameraAndComesBack() {
        start()
        open(QuestionInfoRoute("2"))
        compose.onNodeWithText("Çözümü ekle").performScrollTo().performClick()
        tapText("Fotoğraf çek")

        assertEquals(CameraRoute(singleShot = true), camera)
        compose.runOnUiThread {
            navController.previousBackStackEntry?.savedStateHandle?.set("captured_photo_path", "/yol/cozum.jpg")
        }
        back()

        assertInfo()
        assertEquals(listOf(SolutionSource.CameraFile("/yol/cozum.jpg")), tagging.attached)
    }

    @Test
    fun savingOpensNotebookAndBackDoesNotReturnToResults() {
        start()
        open(ResultsRoute)

        tapText("1 soruyu deftere kaydet")

        assertScreen(NOTEBOOK)
        back()
        assertScreen(HOME)
    }

    @Test
    fun savingShowsTheNotebookListEvenIfTheTabHadAnotherScreenOnTop() {
        start()
        compose.runOnUiThread { navController.openTab(NotebookRoute()) }
        open(QuestionInfoRoute("2"))
        compose.runOnUiThread { navController.openTab(HomeRoute) }
        compose.waitForIdle()
        open(ResultsRoute)

        tapText("1 soruyu deftere kaydet")

        assertScreen(NOTEBOOK)
        back()
        assertScreen(HOME)
    }

    @Test
    fun sor02ShareSendsImageAndLabelsOnceOnDoubleTap() {
        start()
        open(QuestionInfoRoute("2"))

        tapTwice("Paylaş")

        val expected = SharedQuestion("2", tagging.info.value?.imagePath, "Matematik", "Üçgenler")
        assertEquals(listOf(expected), shared)
    }

    @Test
    fun sor02ShareFailureShowsItsReason() {
        val reasons =
            listOf(
                FileNotFoundException() to "Sorunun görseli bulunamadı, paylaşılamadı.",
                IOException() to "Görsel paylaşıma hazırlanamadı. Telefonda boş yer olduğunu kontrol edip yeniden dene.",
                ActivityNotFoundException() to "Görseli paylaşacak bir uygulama bulunamadı.",
            )
        start()
        open(QuestionInfoRoute("2"))

        reasons.forEach { (error, message) ->
            shareError = error
            tap("Paylaş")
            compose.onNodeWithText(message).assertExists()
            compose.mainClock.advanceTimeBy(2_000)
        }
        shareError = null
        tap("Paylaş")

        reasons.forEach { (_, message) -> compose.onNodeWithText(message).assertDoesNotExist() }
        assertEquals(4, shared.size)
        compose.onNode(hasContentDescription("Paylaş")).assertExists()
    }
}
