package com.yanlisdefteri.app.ui.navigation

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isSelectable
import androidx.compose.ui.test.junit4.ComposeContentTestRule
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.navigation.NavHostController
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.yanlisdefteri.app.testing.FakeHomeSource
import com.yanlisdefteri.app.testing.FakeNotebookSource
import com.yanlisdefteri.app.testing.TEST_CLOCK
import com.yanlisdefteri.app.testing.captureScreen
import com.yanlisdefteri.app.testing.fullSummary
import com.yanlisdefteri.app.ui.notebook.SynchronousImages
import com.yanlisdefteri.app.ui.theme.YanlisDefteriTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
@Suppress("TooManyFunctions")
class AppNavHostTest {
    @get:Rule
    val compose = createComposeRule()

    private lateinit var controller: NavHostController

    /** Diğer ekranların yerine yalnız adını yazan hedefler konur. */
    @Composable
    private fun App() {
        controller = rememberNavController()
        AppNavHost(FakeHomeSource(fullSummary), FakeNotebookSource(), TEST_CLOCK, navController = controller) {
            composable<QuestionInfoRoute> { Text("hedef:soru:${it.toRoute<QuestionInfoRoute>().questionId}") }
            composable<TopicsRoute> { Text("hedef:konular") }
            composable<A4Route> { Text("hedef:a4:${it.toRoute<A4Route>().questionIds}") }
            composable<GalleryRoute> { Text("hedef:galeri") }
            composable<CameraRoute> { Text("hedef:kamera") }
            composable<QrScanRoute> { Text("hedef:karekod") }
            composable<SettingsRoute> { Text("hedef:ayarlar") }
            composable<QueueRoute> { Text("hedef:sira") }
            composable<ResultsRoute> { Text("hedef:sonuclar") }
            composable<CardReviewRoute> { Text("hedef:kart") }
            composable<ExamSetupRoute> { Text("hedef:deneme") }
        }
    }

    private fun show() = compose.setContent { YanlisDefteriTheme { SynchronousImages { App() } } }

    private fun back() {
        compose.runOnIdle { controller.popBackStack() }
        compose.waitForIdle()
    }

    @Test
    fun tabsSwitchAndReportSelection() {
        show()
        compose.tab("Ana ekran").assertIsSelected()

        listOf("Defter" to "4 soru", "Konular" to "hedef:konular", "A4" to "hedef:a4:[]").forEach { (label, target) ->
            compose.tab(label).performClick()
            compose.onNodeWithText(target).assertIsDisplayed()
            compose.tab(label).assertIsSelected()
            compose.tab("Ana ekran").assertIsNotSelected()
        }
        compose.tab("Ana ekran").performClick()

        compose.onNodeWithText("A4 hazırla").assertIsDisplayed()
        compose.tab("Ana ekran").assertIsSelected()
    }

    @Test
    fun tabsDoNotPileUpSoBackReturnsHome() {
        show()
        compose.tab("Defter").performClick()
        compose.tab("Konular").performClick()
        compose.tab("A4").performClick()

        back()

        compose.onNodeWithText("A4 hazırla").assertIsDisplayed()
    }

    @Test
    fun homeTabLeavesTopicOpenedFromHome() {
        show()
        compose.onNodeWithText("Olasılık konusunda bu ay 5. yanlış").performScrollTo().performClick()
        compose.onNodeWithText("0 soru gösteriliyor, toplam 4").assertIsDisplayed()
        compose.tab("Defter").assertIsSelected()

        compose.tab("Ana ekran").performClick()

        compose.onNodeWithText("A4 hazırla").assertIsDisplayed()
    }

    @Test
    fun addButtonOpensGalleryWithoutBottomBar() {
        show()

        compose.onNodeWithContentDescription("Soru ekle").performClick()

        compose.onNodeWithText("hedef:galeri").assertIsDisplayed()
        compose.onNodeWithContentDescription("Soru ekle").assertDoesNotExist()
    }

    @Test
    fun homeButtonsReachTheirRoutes() {
        show()

        listOf("Fotoğraf çek" to "hedef:kamera", "Galeri" to "hedef:galeri").forEach { (label, target) ->
            compose.onNodeWithText(label).performClick()
            compose.onNodeWithText(target).assertIsDisplayed()
            back()
        }
        listOf(
            "10 fotoğraf işleniyor" to "hedef:sira",
            "8 soru hazır" to "hedef:sonuclar",
            "A4 hazırla" to "hedef:a4:[]",
            "Bugün tekrar edilecek" to "hedef:kart",
            "Süreli deneme" to "hedef:deneme",
        ).forEach { (label, target) ->
            compose.onNodeWithText(label).performScrollTo().performClick()
            compose.onNodeWithText(target).assertIsDisplayed()
            back()
        }
        listOf("Karekod oku" to "hedef:karekod", "Ayarlar" to "hedef:ayarlar").forEach { (label, target) ->
            compose.onNodeWithContentDescription(label).performClick()
            compose.onNodeWithText(target).assertIsDisplayed()
            back()
        }
    }

    @Test
    fun notebookOpensQuestionInfoAndA4WithStringIds() {
        show()
        compose.tab("Defter").performClick()
        compose.onNodeWithText("Sık liste").performClick()
        compose.onNodeWithText("Basınç").performClick()
        compose.onNodeWithText("hedef:soru:3").assertIsDisplayed()
        back()

        compose.onNodeWithContentDescription("Basınç seç").performClick()
        compose.onNodeWithText("A4 yap").performClick()

        compose.onNodeWithText("hedef:a4:[3]").assertIsDisplayed()
    }

    @Test
    fun homeWithBottomBarScreenshot() {
        val files = compose.captureScreen("app-home") { App() }

        assertEquals(2, files.size)
    }

    @Test
    fun smallScreenWithLargeFontStaysReachable() {
        compose.captureScreen("app-home-small") {
            val density = LocalDensity.current.density
            CompositionLocalProvider(LocalDensity provides Density(density, fontScale = 1.5f)) {
                Box(Modifier.size(360.dp, 640.dp)) { App() }
            }
        }

        listOf("Fotoğraf çek", "Galeri", "Ana ekran", "Defter", "Konular", "A4").forEach { compose.assertWordsStayWhole(it) }
        listOf("A4 hazırla", "Bugün tekrar edilecek", "Süreli deneme").forEach {
            compose.onNodeWithText(it).performScrollTo().assertIsDisplayed()
        }
        listOf("Ana ekran", "Defter", "Konular", "A4").forEach { compose.tab(it).assertIsDisplayed() }
    }
}

private fun ComposeContentTestRule.assertWordsStayWhole(label: String) {
    val layouts = mutableListOf<TextLayoutResult>()
    onNodeWithText(label, useUnmergedTree = true)
        .performSemanticsAction(SemanticsActions.GetTextLayoutResult) { it(layouts) }
    val layout = layouts.single()
    assertFalse("$label dikeyde kesildi", layout.didOverflowHeight)
    assertEquals("$label eksik çizildi", label.length, layout.getLineEnd(layout.lineCount - 1, visibleEnd = true))
    for (line in 0 until layout.lineCount - 1) {
        assertEquals("$label sözcük ortasından bölündü", ' ', label[layout.getLineEnd(line) - 1])
    }
}

private fun ComposeContentTestRule.tab(label: String) = onNode(hasText(label) and isSelectable())
