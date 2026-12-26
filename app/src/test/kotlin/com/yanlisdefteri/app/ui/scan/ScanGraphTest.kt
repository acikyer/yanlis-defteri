package com.yanlisdefteri.app.ui.scan

import androidx.compose.foundation.layout.Column
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.yanlisdefteri.app.scan.ScannedQuestion
import com.yanlisdefteri.app.scan.ScannedQuestions
import com.yanlisdefteri.app.testing.Covers
import com.yanlisdefteri.app.ui.navigation.HomeRoute
import com.yanlisdefteri.app.ui.navigation.QrScanRoute
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

private object NoQuestions : ScannedQuestions {
    override suspend fun find(id: String): ScannedQuestion? = null

    override suspend fun record(
        id: String,
        solved: Boolean,
    ) = true
}

@RunWith(AndroidJUnit4::class)
class ScanGraphTest {
    @get:Rule
    val compose = createComposeRule()

    private lateinit var navigation: NavHostController
    private var closed = 0
    private val opened = mutableListOf<String>()

    private fun show() {
        compose.setContent {
            navigation = rememberNavController()
            NavHost(navigation, startDestination = HomeRoute) {
                composable<HomeRoute> { Text("ana ekran") }
                scanGraph(
                    navigation,
                    NoQuestions,
                    onClose = {
                        closed++
                        navigation.popBackStack()
                    },
                    onOpenQuestion = {
                        opened += it
                        navigation.navigate(HomeRoute)
                    },
                ) { _, close, open ->
                    Column {
                        Button(onClick = close) { Text("kapat") }
                        Button(onClick = { open("7") }) { Text("soru") }
                    }
                }
            }
        }
        compose.runOnUiThread { navigation.navigate(QrScanRoute) }
        compose.waitForIdle()
    }

    private fun tapTwice(text: String) {
        compose.mainClock.autoAdvance = false
        repeat(2) { compose.onNodeWithText(text).performClick() }
        compose.mainClock.autoAdvance = true
    }

    @Test
    @Covers("KRK-01")
    fun doubleTapOnCloseLeavesOnce() {
        show()

        tapTwice("kapat")

        assertEquals(1, closed)
        compose.onNodeWithText("ana ekran").assertIsDisplayed()
    }

    @Test
    @Covers("KRK-05")
    fun doubleTapOnQuestionOpensItOnce() {
        show()

        tapTwice("soru")

        assertEquals(listOf("7"), opened)
    }
}
