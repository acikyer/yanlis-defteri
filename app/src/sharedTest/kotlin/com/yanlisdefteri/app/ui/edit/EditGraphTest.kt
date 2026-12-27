package com.yanlisdefteri.app.ui.edit

import androidx.activity.OnBackPressedDispatcher
import androidx.activity.compose.LocalOnBackPressedDispatcherOwner
import androidx.compose.material3.Text
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.yanlisdefteri.app.testing.Covers
import com.yanlisdefteri.app.ui.navigation.EditRoute
import com.yanlisdefteri.app.ui.navigation.HomeRoute
import com.yanlisdefteri.app.ui.navigation.editGraph
import com.yanlisdefteri.app.ui.theme.YanlisDefteriTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class EditGraphTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    @Covers("DUZ-04", "KIR-01")
    fun duz04CropOpensSplitScreenAndReturningReloads() {
        val gateway = FakeEditGateway()
        compose.setContent {
            YanlisDefteriTheme {
                val navController = rememberNavController()
                NavHost(navController, startDestination = EditRoute("2")) {
                    editGraph(navController, gateway, onEdited = {}, onSplit = {})
                }
            }
        }
        compose.onNodeWithText("Kırp").performScrollTo().performClick()
        compose.onNodeWithText("Soruları ayır").assertExists()
        compose.onNodeWithContentDescription("2. çerçeve").assertExists()
        val rendered = gateway.previews.size

        compose.onNodeWithContentDescription("Kapat").performClick()
        compose.waitForIdle()

        compose.onNodeWithText("Düzeltme").assertExists()
        assertEquals(rendered + 1, gateway.previews.size)
        assertEquals(0, gateway.splits.size)
    }

    private lateinit var navController: NavHostController
    private var back: OnBackPressedDispatcher? = null

    private fun showOverHome() {
        compose.setContent {
            YanlisDefteriTheme {
                back = LocalOnBackPressedDispatcherOwner.current?.onBackPressedDispatcher
                navController = rememberNavController()
                NavHost(navController, startDestination = HomeRoute) {
                    composable<HomeRoute> { Text("Ana") }
                    editGraph(navController, FakeEditGateway(), onEdited = {}, onSplit = {})
                }
            }
        }
        compose.runOnUiThread { navController.navigate(EditRoute("2")) }
        compose.waitForIdle()
    }

    private fun tapTwice(description: String) {
        val click =
            compose
                .onNodeWithContentDescription(description)
                .fetchSemanticsNode()
                .config[SemanticsActions.OnClick]
        compose.runOnUiThread {
            click.action?.invoke()
            click.action?.invoke()
        }
        compose.waitForIdle()
    }

    private fun pressBack() {
        compose.waitForIdle()
        compose.runOnUiThread { checkNotNull(back).onBackPressed() }
        compose.waitForIdle()
    }

    @Test
    fun doubleTapOnCloseAndBackLeavesOneScreenEach() {
        showOverHome()
        compose.onNodeWithText("Kırp").performScrollTo().performClick()

        tapTwice("Kapat")
        compose.onNodeWithText("Düzeltme").assertExists()

        tapTwice("Geri")
        compose.onNodeWithText("Ana").assertExists()
    }

    @Test
    fun systemBackReturnsFromSplitThenFromEdit() {
        showOverHome()
        compose.onNodeWithText("Kırp").performScrollTo().performClick()

        pressBack()
        compose.onNodeWithText("Düzeltme").assertExists()
        pressBack()
        compose.onNodeWithText("Ana").assertExists()
    }
}
