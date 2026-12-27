package com.yanlisdefteri.app.ui.queue

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.unit.Dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.yanlisdefteri.app.capture.QueueItem
import com.yanlisdefteri.app.capture.QueueStatus
import com.yanlisdefteri.app.ui.theme.YanlisDefteriTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.Instant
import java.time.ZoneId

private const val TARGET_INDEX = 40
private const val HEADER_ITEMS = 2

/** Liste yeniden yüklenirken uzun sıradaki kaydırma konumu kaybolmaz. */
@RunWith(AndroidJUnit4::class)
class OfflineQueueScrollTest {
    @get:Rule
    val compose = createComposeRule()

    private val now = Instant.parse("2026-03-10T12:00:00Z")
    private val zone = ZoneId.of("UTC")
    private val items =
        List(60) { QueueItem("p$it", QueueStatus.LABEL_PENDING, null, now.minusSeconds(it * 60L), "q$it") }
    private val loaded = OfflineQueueUiState(loading = false, pending = items, now = now, zone = zone)
    private val targetTitle =
        formatAddedAt(items[TARGET_INDEX - HEADER_ITEMS].addedAt, now, zone, DayWords("Bugün", "Dün"))

    private var state by mutableStateOf(loaded)
    private var onScreen by mutableStateOf(true)

    @Composable
    private fun Screen() {
        YanlisDefteriTheme {
            OfflineQueueContent(state, onBack = {}, onLabelManually = {}, onOpenCamera = {})
        }
    }

    private fun scrollDown(): Dp {
        compose.onNode(hasScrollToIndexAction()).performScrollToIndex(TARGET_INDEX)
        return targetTop()
    }

    private fun targetTop(): Dp {
        val row = compose.onNodeWithText(targetTitle)
        row.assertIsDisplayed()
        return row.getUnclippedBoundsInRoot().top
    }

    private fun assertLoadingWithHeader() {
        compose.onNodeWithText(targetTitle).assertDoesNotExist()
        compose.onNodeWithContentDescription("Geri").assertIsDisplayed()
    }

    @Test
    fun positionSurvivesReload() {
        compose.setContent { Screen() }
        val before = scrollDown()

        state = OfflineQueueUiState()
        assertLoadingWithHeader()
        state = loaded

        assertEquals(before, targetTop())
    }

    @Test
    fun positionSurvivesLeavingAndReturningWhileLoading() {
        compose.setContent {
            val holder = rememberSaveableStateHolder()
            if (onScreen) holder.SaveableStateProvider("queue") { Screen() }
        }
        val before = scrollDown()

        onScreen = false
        compose.waitForIdle()
        state = OfflineQueueUiState()
        onScreen = true
        assertLoadingWithHeader()
        state = loaded

        assertEquals(before, targetTop())
    }
}
