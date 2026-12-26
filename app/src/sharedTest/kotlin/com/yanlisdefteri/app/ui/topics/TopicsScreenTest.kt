package com.yanlisdefteri.app.ui.topics

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.assertHasNoClickAction
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.yanlisdefteri.app.testing.captureScreen
import com.yanlisdefteri.app.ui.theme.YanlisDefteriTheme
import com.yanlisdefteri.core.model.Subject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
@Suppress("TooManyFunctions")
class TopicsScreenTest {
    @get:Rule
    val compose = createComposeRule()

    private val events = mutableListOf<String>()

    @Composable
    private fun Screen(state: TopicsUiState = content()) {
        TopicsScreen(
            state = state,
            onOpenTopic = { events += "topic:$it" },
            onOpenBook = { book, test -> events += "book:$book:$test" },
            onOpenRanking = { events += "ranking" },
            onRetry = { events += "retry" },
        )
    }

    private fun show(state: TopicsUiState = content()) = compose.setContent { YanlisDefteriTheme { Screen(state) } }

    private fun stateOf(text: String) = SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, text)

    @Test
    fun mapShowsSummaryAndReportsClicks() {
        val files = compose.captureScreen("topics-map") { Screen() }

        assertTrue(files.all { it.length() > 0 })
        compose.onNodeWithText("17 yanlış tekrar bekliyor. En çok $PROBABILITY_NAME.").assertIsDisplayed()
        compose.onNodeWithText(PROBABILITY_NAME).assert(stateOf("5 yanlış bekliyor, en zayıf konu"))
        compose.onNodeWithText(PROBABILITY_NAME).assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Button))
        compose.onNodeWithText("Üslü İfadeler").assert(stateOf("3 yanlış bekliyor"))
        compose.onNodeWithText(PROBABILITY_NAME).performScrollTo().performClick()
        compose.onNodeWithText("Çarpanlar ve Katlar").performScrollTo().performClick()
        compose.onNodeWithContentDescription("Liste olarak gör").performClick()

        assertEquals(listOf("topic:$PROBABILITY", "topic:$FACTORS", "ranking"), events)
    }

    @Test
    fun tilesWithoutRecordsAreNotClickable() {
        show()

        compose.onNodeWithText("Eşitsizlikler").assertHasNoClickAction()
        compose.onNodeWithText("Üçgenler").assertHasClickAction().assertHeightIsAtLeast(48.dp)
    }

    @Test
    fun subjectChipsChangeTheSummary() {
        show(content(entries(2, PRESSURE, Subject.SCIENCE) + entry(TEEN_LIFE, Subject.ENGLISH, learned = true)))

        compose.onNodeWithText("Bu derste henüz kayıt yok.").assertIsDisplayed()
        compose.onNodeWithText("Fen").performClick()
        compose.onNodeWithText("2 yanlış tekrar bekliyor. En çok Basınç.").assertIsDisplayed()
        compose.onNodeWithText("İngilizce").performClick()
        compose.onNodeWithText("Bu dersteki yanlışların hepsi öğrenildi.").assertIsDisplayed()
    }

    @Test
    fun emptyMapShowsEveryTileAsNoRecord() {
        val files = compose.captureScreen("topics-map-empty") { Screen(content(emptyList())) }

        assertTrue(files.all { it.length() > 0 })
        compose.onNodeWithText("Bu derste henüz kayıt yok.").assertIsDisplayed()
        compose.onNodeWithText(PROBABILITY_NAME).assertHasNoClickAction()
        assertEquals(12, compose.onAllNodesWithText("Kayıt yok").fetchSemanticsNodes().size)
    }

    @Test
    fun loadingStateIsAnnounced() {
        show(TopicsUiState.Loading)

        compose.onNodeWithContentDescription("Yükleniyor").assertIsDisplayed()
    }

    @Test
    fun failedStateExplainsAndOffersRetry() {
        show(TopicsUiState.Failed)

        compose.onNodeWithText("Sorular açılamadı").assertIsDisplayed()
        compose.onNodeWithText("Kayıtlar okunurken bir sorun oldu.").assertIsDisplayed()
        compose.onNodeWithText("Tekrar dene").performScrollTo().performClick()

        assertEquals(listOf("retry"), events)
    }

    @Test
    fun tabAndSubjectSurviveRestore() {
        val restoration = StateRestorationTester(compose)
        restoration.setContent { YanlisDefteriTheme { Screen() } }
        compose.onNodeWithText("Fen").performClick()
        compose.onNodeWithText("Kitaplar").performClick()

        restoration.emulateSavedInstanceStateRestore()

        compose.onNodeWithText("Kitaplar").assertIsSelected()
        // İlk "Konular" ekran başlığı, ikincisi sekmedir.
        compose.onAllNodesWithText("Konular")[1].performClick()
        compose.onNodeWithText("4 yanlış tekrar bekliyor. En çok Basınç.").assertIsDisplayed()
    }

    @Test
    fun largeFontDoesNotClipTiles() {
        compose.setContent {
            val density = LocalDensity.current.density
            CompositionLocalProvider(LocalDensity provides Density(density, fontScale = 2f)) {
                YanlisDefteriTheme { Screen() }
            }
        }

        listOf("Çarpanlar ve Katlar", "Geometrik Cisimler", "Eşlik ve Benzerlik").forEach { name ->
            val node = compose.onNodeWithText(name).performScrollTo().assertIsDisplayed()
            val layouts = mutableListOf<TextLayoutResult>()
            val semantics = compose.onNodeWithText(name, useUnmergedTree = true).fetchSemanticsNode()
            assertEquals(true, semantics.config[SemanticsActions.GetTextLayoutResult].action?.invoke(layouts))
            assertFalse(name, layouts.single().hasVisualOverflow)
            assertTrue(node.fetchSemanticsNode().size.height >= semantics.size.height)
        }
    }
}
