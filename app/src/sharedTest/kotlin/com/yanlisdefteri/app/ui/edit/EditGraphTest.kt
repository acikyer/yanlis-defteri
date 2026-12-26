package com.yanlisdefteri.app.ui.edit

import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.rememberNavController
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.yanlisdefteri.app.ui.navigation.EditRoute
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
    fun duz04CropOpensSplitScreenAndReturningReloads() {
        val gateway = FakeEditGateway()
        compose.setContent {
            YanlisDefteriTheme {
                val navController = rememberNavController()
                NavHost(navController, startDestination = EditRoute(2)) {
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
    }
}
