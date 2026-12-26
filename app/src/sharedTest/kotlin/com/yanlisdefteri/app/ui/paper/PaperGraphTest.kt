package com.yanlisdefteri.app.ui.paper

import androidx.compose.runtime.Composable
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.rememberNavController
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.yanlisdefteri.app.testing.Covers
import com.yanlisdefteri.app.testing.PaperFixture
import com.yanlisdefteri.app.ui.navigation.A4Route
import com.yanlisdefteri.app.ui.navigation.PaperPreviewRoute
import com.yanlisdefteri.app.ui.notebook.SynchronousImages
import com.yanlisdefteri.app.ui.theme.YanlisDefteriTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class PaperGraphTest {
    @get:Rule
    val compose = createComposeRule()

    private lateinit var navigation: NavHostController

    private fun show(fixture: PaperFixture) {
        compose.setContent { Graph(fixture) }
    }

    @Composable
    private fun Graph(fixture: PaperFixture) {
        YanlisDefteriTheme {
            navigation = rememberNavController()
            SynchronousImages {
                NavHost(navigation, startDestination = A4Route(listOf("2", "3", "2"))) {
                    paperGraph(navigation, fixture.dependencies, onAddQuestions = {}, onPrint = {})
                }
            }
        }
    }

    @Test
    @Covers("KAG-01", "KAG-05", "KAG-10", "AYK-10", "ONI-01")
    fun routeIdsAreAddedOnceAndScreensReturnBack() {
        val fixture = PaperFixture(queued = listOf("1"))
        show(fixture)
        compose.waitForIdle()
        assertEquals(listOf("1", "2", "3"), fixture.queuedIds())
        compose.onNodeWithContentDescription("Üçgenler, çıkar").performClick()

        compose.onNodeWithContentDescription("Başlık, tarih ve logo").performClick()
        compose.onNodeWithText("Kâğıt ayarları").assertIsDisplayed()
        compose.onNodeWithText("Kaydet").performClick()
        compose.onNodeWithText("A4 hazırla").assertIsDisplayed()

        compose.onNodeWithText("Önizle").performClick()
        compose.waitUntil(5_000) { compose.onAllNodes(hasContentDescription("Sayfa 1 / 3")).fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithContentDescription("Geri").performClick()

        compose.onNodeWithText("2 soru seçili").assertIsDisplayed()
        assertEquals(listOf("1", "3"), fixture.queuedIds())
    }

    @Test
    @Covers("KAG-05")
    fun idsArrivingOnTheOpenScreenAreAddedOnceAndNotAfterReturning() {
        val fixture = PaperFixture(queued = emptyList())
        show(fixture)
        compose.waitForIdle()
        compose.onNodeWithContentDescription("Üçgenler, çıkar").performClick()

        compose.runOnUiThread { navigation.navigate(A4Route(listOf("1", "2"))) { launchSingleTop = true } }
        compose.waitForIdle()
        assertEquals(listOf("3", "1", "2"), fixture.queuedIds())

        compose.onNodeWithContentDescription("Üçgenler, çıkar").performClick()
        compose.onNodeWithContentDescription("Başlık, tarih ve logo").performClick()
        compose.onNodeWithContentDescription("Geri").performClick()
        compose.waitForIdle()
        assertEquals(listOf("3", "1"), fixture.queuedIds())
    }

    @Test
    fun recreationDoesNotAddRouteIdsAgain() {
        val fixture = PaperFixture(queued = emptyList())
        val restoration = StateRestorationTester(compose)
        restoration.setContent { Graph(fixture) }
        compose.waitForIdle()
        compose.onNodeWithContentDescription("Üçgenler, çıkar").performClick()

        restoration.emulateSavedInstanceStateRestore()
        compose.waitForIdle()

        assertEquals(listOf("3"), fixture.queuedIds())
    }

    @Test
    fun previewWithIdsLeavesTheDraftAlone() {
        val fixture = PaperFixture(queued = listOf("1"))
        show(fixture)

        compose.runOnUiThread { navigation.navigate(PaperPreviewRoute(listOf("3"))) }
        compose.waitForIdle()

        assertEquals(
            listOf("3"),
            fixture.maker.requests
                .last()
                .items
                .map { it.question.id },
        )
        assertEquals(listOf("1", "2", "3"), fixture.queuedIds())
    }
}
