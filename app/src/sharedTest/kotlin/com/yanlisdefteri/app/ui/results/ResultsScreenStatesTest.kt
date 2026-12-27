package com.yanlisdefteri.app.ui.results

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.yanlisdefteri.app.processing.LabelProblem
import com.yanlisdefteri.app.testing.captureScreen
import com.yanlisdefteri.app.ui.components.LocalImageContext
import com.yanlisdefteri.app.ui.theme.YanlisDefteriTheme
import kotlinx.coroutines.Dispatchers
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate

@RunWith(AndroidJUnit4::class)
class ResultsScreenStatesTest {
    @get:Rule
    val compose = createComposeRule()

    private val events = mutableListOf<String>()
    private val actions = recordingActions(events)

    @Test
    fun waitingLabelNamesItsReason() {
        val pending = listOf(draft("1", topic = null, labelPending = true))
        var problem by mutableStateOf(LabelProblem.OFFLINE)
        var drafts by mutableStateOf(pending)
        compose.setContent {
            YanlisDefteriTheme {
                val state = loaded(drafts)
                ResultsScreen(state.copy(snapshot = state.snapshot.copy(labelProblem = problem)), actions)
            }
        }
        val server = "Yapay zekâ sunucusu yanıt vermiyor, yeniden denenecek"
        compose.onNodeWithText(server).assertDoesNotExist()
        compose
            .onNodeWithText("Yapay zekâ sunucusuna ulaşılamadı, bağlantını ve adresi kontrol et")
            .assertIsDisplayed()

        problem = LabelProblem.SERVER

        compose.onNodeWithText(server).assertIsDisplayed()
        compose.onNodeWithContentDescription("Soru 1, Etiket bekliyor").assertExists()
        drafts = listOf(draft("1"))
        compose.onNodeWithText(server).assertDoesNotExist()
    }

    @Test
    fun saveErrorIsShownWithDraftsStillListed() {
        val state = loaded(listOf(draft("1"))).copy(actionError = ResultsError.STORAGE)
        compose.setContent { YanlisDefteriTheme { ResultsScreen(state, actions) } }

        compose.onNodeWithText("Telefondaki kayıtlara erişilemedi", substring = true).assertIsDisplayed()
        compose.onNodeWithContentDescription("Soru 1, Üçgenler").assertExists()
        compose.onNodeWithText("1 soruyu deftere kaydet").assertIsEnabled()
    }

    @Test
    fun emptyLoadingAndErrorStates() {
        var state by mutableStateOf(ResultsUiState())
        compose.setContent { YanlisDefteriTheme { ResultsScreen(state, actions) } }
        compose.onNodeWithContentDescription("Yükleniyor").assertExists()

        state = ResultsUiState(loading = false, loadError = ResultsError.UNKNOWN)
        compose.onNodeWithText("Yeniden dene").performClick()
        assertEquals(listOf("retry"), events)

        state = loaded()
        compose.onNodeWithText("Sonuç yok").assertIsDisplayed()
        compose.onNodeWithText("0 soruyu deftere kaydet").assertDoesNotExist()
    }

    @Test
    fun resultsScreenshot() {
        val topics = listOf("Üçgenler", "Olasılık", "Basınç", "Üslü İfadeler", "Veri Analizi", "Özdeşlikler", null, "Olasılık")
        val image = sampleImage("soru", listOf("Bir merdiven duvara", "yaslanmıştır.", "", "Yükseklik kaç m?", "A) 10   B) 11"))
        val drafts =
            topics.mapIndexed { index, topic ->
                draft(
                    "${index + 1}",
                    topic = topic,
                    path = image,
                    lowQuality = index == 5,
                    labelPending = topic == null,
                    duplicateOf = if (index == 0) "50" else null,
                )
            }
        val state =
            loaded(drafts, listOf(failed("20", path = image), failed("21", reason = null)), processing = 1)
                .copy(duplicateHint = DuplicateHint("Üçgenler", LocalDate.of(2026, 12, 12)))

        compose.captureScreen("results") {
            CompositionLocalProvider(LocalImageContext provides Dispatchers.Unconfined) { ResultsScreen(state, actions) }
        }
    }

    @Test
    fun narrowScreenWithLargeFontKeepsActionsVisible() {
        val drafts = listOf(draft("1", topic = "Üslü İfadeler"), draft("2", topic = null, labelPending = true))
        val state = loaded(drafts, failed = listOf(failed("3")))

        compose.captureScreen("results-large-font") { NarrowLargeFont { ResultsScreen(state, actions) } }

        compose.onNodeWithText("Yeniden çek").assertIsDisplayed()
        compose.onNodeWithText("Yine de kaydet").assertExists()
        compose.onNodeWithText("Fotoğrafı sil").assertExists()
        compose.onNodeWithText("2 soruyu deftere kaydet").assertIsDisplayed()
    }
}
