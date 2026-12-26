package com.yanlisdefteri.app.ui.home

import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.yanlisdefteri.app.testing.captureScreen
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class HomeScreenTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun emptyHomeShowsTitleAndMessageWithoutAnyButton() {
        val files = compose.captureScreen("home-empty") { HomeScreen() }

        compose.onNodeWithText("Yanlış defteri").assertIsDisplayed()
        compose.onNodeWithText("Defterin boş").assertIsDisplayed()
        compose.onNodeWithText("Yanlış yaptığın soruların fotoğrafları burada toplanacak.").assertIsDisplayed()
        compose.onAllNodes(hasClickAction()).assertCountEquals(0)
        assertTrue(files.all { it.length() > 0 })
    }
}
