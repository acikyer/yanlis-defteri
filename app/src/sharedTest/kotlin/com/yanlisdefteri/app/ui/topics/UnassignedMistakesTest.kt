package com.yanlisdefteri.app.ui.topics

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.yanlisdefteri.app.ui.theme.YanlisDefteriTheme
import com.yanlisdefteri.core.model.NotebookEntry
import com.yanlisdefteri.core.model.Subject
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class UnassignedMistakesTest {
    @get:Rule
    val compose = createComposeRule()

    private fun showMap(records: List<NotebookEntry>) =
        compose.setContent { YanlisDefteriTheme { TopicsScreen(content(records), {}, { _, _ -> }, {}, {}) } }

    private fun showRanking(records: List<NotebookEntry>) =
        compose.setContent { YanlisDefteriTheme { TopicRankingScreen(content(records), {}, {}, {}) } }

    @Test
    fun mistakesWithoutTopicAreCountedInTheSummary() {
        showMap(entries(2, PROBABILITY) + entry() + entry("yok"))

        compose.onNodeWithText("4 yanlış tekrar bekliyor. En çok $PROBABILITY_NAME.").assertIsDisplayed()
        compose.onNodeWithText("2 yanlışın konusu yazılmamış.").assertIsDisplayed()
    }

    @Test
    fun onlyMistakesWithoutTopicAreNeitherEmptyNorDone() {
        showMap(listOf(entry(), entry(subject = Subject.SCIENCE, learned = true)))

        compose.onNodeWithText("1 yanlış tekrar bekliyor.").assertIsDisplayed()
        compose.onNodeWithText("1 yanlışın konusu yazılmamış.").assertIsDisplayed()
        compose.onNodeWithText("En çok", substring = true).assertDoesNotExist()
        compose.onNodeWithText("Fen").performClick()
        compose.onNodeWithText("Bu dersteki yanlışların hepsi öğrenildi.").assertIsDisplayed()
        compose.onNodeWithText("konusu yazılmamış", substring = true).assertDoesNotExist()
    }

    @Test
    fun rankingEndsWithMistakesWithoutTopicOfAllSubjects() {
        val records = entries(2, PRESSURE, Subject.SCIENCE) + entry() + entry(subject = null)
        showRanking(records)

        compose.onNodeWithText("Basınç").assertIsDisplayed()
        compose.onNodeWithText("2 yanlışın konusu yazılmamış.").assertIsDisplayed()
        compose.onNodeWithText("Bekleyen yanlış yok").assertDoesNotExist()
    }

    @Test
    fun rankingWithOnlyMistakesWithoutTopicIsNotEmpty() {
        showRanking(listOf(entry(subject = null)))

        compose.onNodeWithText("1 yanlışın konusu yazılmamış.").assertIsDisplayed()
        compose.onNodeWithText("Bekleyen yanlış yok").assertDoesNotExist()
    }
}
