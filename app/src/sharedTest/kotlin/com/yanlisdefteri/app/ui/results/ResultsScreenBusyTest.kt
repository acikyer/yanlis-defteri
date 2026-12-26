package com.yanlisdefteri.app.ui.results

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.yanlisdefteri.core.model.RetakeReason
import com.yanlisdefteri.app.testing.QueueDispatcher
import com.yanlisdefteri.app.ui.components.LocalImageContext
import com.yanlisdefteri.app.ui.theme.YanlisDefteriTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ResultsScreenBusyTest {
    @get:Rule
    val compose = createComposeRule()

    private val actions = recordingActions(mutableListOf())

    private fun show(state: ResultsUiState) {
        compose.setContent { YanlisDefteriTheme { ResultsScreen(state, actions) } }
    }

    @Test
    fun son06EverythingIsDisabledWhileSaving() {
        show(
            loaded(listOf(draft("1"), draft("2", duplicateOf = "50")), listOf(failed("5", RetakeReason.Blurry)))
                .copy(saving = true),
        )

        compose.onNodeWithContentDescription("Geri").assertIsNotEnabled()
        compose.onNodeWithContentDescription("Soru 1, Üçgenler").assertIsNotEnabled()
        compose.onNodeWithText("1 soru defterde zaten var").assertIsNotEnabled()
        compose.onNodeWithText("Yeniden çek").assertIsNotEnabled()
        compose.onNodeWithText("Yine de kaydet").assertIsNotEnabled()
        compose.onNodeWithText("Soruları elle ayır").assertIsNotEnabled()
        compose.onNodeWithText("Fotoğrafı sil").assertIsNotEnabled()
    }

    @Test
    fun son04RetakeIsDisabledWhileThatPhotoIsBusy() {
        show(loaded(failed = listOf(failed("5"))).copy(busyPhotoIds = setOf("5")))

        compose.onNodeWithText("Yeniden çek").assertIsNotEnabled()
    }

    @Test
    fun remainingCellKeepsItsImageWhenAnEarlierQuestionLeaves() {
        val dispatcher = QueueDispatcher()
        var state by mutableStateOf(loaded(listOf(draft("1"), draft("2"), draft("3"))))
        compose.setContent {
            YanlisDefteriTheme {
                CompositionLocalProvider(LocalImageContext provides dispatcher) { ResultsScreen(state, actions) }
            }
        }
        compose.waitForIdle()
        compose.runOnUiThread { dispatcher.runAll() }
        compose.waitForIdle()

        state = loaded(listOf(draft("1"), draft("3")))
        compose.waitForIdle()

        assertEquals(0, dispatcher.pending)
    }
}
