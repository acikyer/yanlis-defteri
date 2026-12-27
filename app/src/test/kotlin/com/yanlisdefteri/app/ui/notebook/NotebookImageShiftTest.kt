package com.yanlisdefteri.app.ui.notebook

import androidx.compose.foundation.layout.width
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.isToggleable
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.yanlisdefteri.app.testing.syntheticImage
import com.yanlisdefteri.app.ui.components.LocalImageDispatcher
import com.yanlisdefteri.app.ui.components.QuestionImage
import com.yanlisdefteri.app.ui.theme.YanlisDefteriTheme
import kotlinx.coroutines.CoroutineDispatcher
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import kotlin.coroutines.CoroutineContext

/** Görsel, parmak kutunun üstündeyken gelirse kart uzar ve dokunuş kaybolur. */
@RunWith(AndroidJUnit4::class)
class NotebookImageShiftTest {
    @get:Rule
    val compose = createComposeRule()

    private class HeldDispatcher : CoroutineDispatcher() {
        private val queued = ArrayDeque<Runnable>()

        override fun dispatch(
            context: CoroutineContext,
            block: Runnable,
        ) {
            queued.add(block)
        }

        fun release() {
            while (queued.isNotEmpty()) queued.removeFirst().run()
        }
    }

    @Test
    fun tapSurvivesAnImageArrivingWhileTheFingerIsDown() {
        val images = HeldDispatcher()
        val toggled = mutableListOf<String>()
        val state = readyState()
        val actions =
            NotebookActions(
                onSearch = {},
                onFilter = {},
                onTeacherList = {},
                onSelectSubject = {},
                onOpenQuestion = {},
                onToggle = { toggled += it },
                onSelectAll = {},
                onClearSelection = {},
                onTag = {},
                onMakeA4 = {},
                onRetry = {},
                onDismissNotice = {},
            )
        compose.setContent {
            YanlisDefteriTheme {
                CompositionLocalProvider(LocalImageDispatcher provides images) { NotebookScreen(state, actions) }
            }
        }
        val box = compose.onAllNodes(isToggleable()).onFirst()

        box.performTouchInput { down(center) }
        compose.runOnIdle { images.release() }
        compose.waitForIdle()
        // Gerçek parmak kalkmadan önce hareket olayı üretir.
        box.performTouchInput {
            moveBy(Offset.Zero)
            up()
        }
        compose.waitForIdle()

        assertEquals(listOf(state.visible.first().id), toggled)
    }

    @Test
    fun cardKeepsItsHeightWhenASampledImageArrives() {
        val images = HeldDispatcher()
        // Tek sayılı boyut: örneklenen bitmap'in oranı dosyanınkinden farklı çıkar.
        val path = syntheticImage("uzun soru", 2407, 1600).path
        compose.setContent {
            YanlisDefteriTheme {
                // 1 dp = 1 px olmalı ki örnekleme ve yuvarlama farkı cihazdan bağımsız çıksın.
                CompositionLocalProvider(LocalImageDispatcher provides images, LocalDensity provides Density(1f)) {
                    QuestionImage(path, "soru", Modifier.width(300.dp).testTag("card"), maxHeight = Dp.Infinity)
                }
            }
        }
        val card = compose.onNodeWithTag("card")
        val before = card.fetchSemanticsNode().size

        compose.runOnIdle { images.release() }

        compose.onNodeWithContentDescription("soru").assertExists()
        assertEquals(before, card.fetchSemanticsNode().size)
    }
}
