package com.yanlisdefteri.app.ui.queue

import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.yanlisdefteri.app.testing.captureScreen
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/** Kısa ekran ve büyük yazıda boş sıranın düğmesi ezilmez, başlık yerinde kalır. */
@RunWith(AndroidJUnit4::class)
@Config(qualifiers = "w640dp-h360dp-land-xhdpi", fontScale = 2f)
class EmptyQueueSmallScreenTest {
    @get:Rule
    val compose = createComposeRule()

    private var added = 0

    private fun assertAddReachable(unsavedCount: Int) {
        compose.captureScreen("queue-empty-small-$unsavedCount") {
            QueueContent(
                state = QueueUiState(loading = false, unsavedCount = unsavedCount),
                onBack = {},
                onAddPhotos = { added++ },
                onOpenResults = {},
                onOpenOffline = {},
                onRetry = {},
            )
        }

        val add = compose.onNodeWithText("Sıraya fotoğraf ekle")
        add.performScrollTo().assertIsDisplayed().assertHeightIsAtLeast(48.dp)
        add.performClick()
        compose.onNodeWithContentDescription("Geri").assertIsDisplayed()

        assertEquals(1, added)
    }

    @Test
    fun addButtonIsReachableWithoutTheStrip() = assertAddReachable(0)

    @Test
    fun addButtonIsReachableBelowTheStrip() = assertAddReachable(1)
}
