package com.yanlisdefteri.app.ui.share

import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.lifecycle.SavedStateHandle
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.yanlisdefteri.app.share.SharedContent
import com.yanlisdefteri.app.testing.FakeIntake
import com.yanlisdefteri.app.testing.inboxWith
import com.yanlisdefteri.app.testing.offer
import com.yanlisdefteri.app.testing.sharedUris
import com.yanlisdefteri.app.ui.theme.YanlisDefteriTheme
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.shadows.ShadowToast

// Toast metni yalnız Robolectric gölgesinden okunabildiği için sharedTest dışındadır.
@RunWith(AndroidJUnit4::class)
class UnreadableToastTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun partlyUnreadableImportSaysHowMany() {
        val intake = FakeIntake().apply { unreadable = 1 }
        val inbox = inboxWith(SharedContent.Images(sharedUris(3)))
        var imports = 0
        val viewModel = SharedPhotosViewModel(inbox, intake, CoroutineScope(Dispatchers.Main), SavedStateHandle())
        compose.setContent { YanlisDefteriTheme { SharedPhotosScreen(viewModel, {}, { imports++ }) } }

        compose.onNodeWithText("3 fotoğrafı işle").performClick()
        compose.waitForIdle()

        assertEquals("1 fotoğraf okunamadı, diğerleri sıraya girdi.", ShadowToast.getTextOfLatestToast())
        assertEquals(1, imports)
    }

    @Test
    fun aShareDuringAPartlyUnreadableImportStillSaysHowMany() {
        val gate = CompletableDeferred<Unit>()
        val intake =
            FakeIntake().apply {
                unreadable = 1
                this.gate = gate
            }
        val inbox = inboxWith(SharedContent.Images(sharedUris(3)))
        var imports = 0
        val viewModel = SharedPhotosViewModel(inbox, intake, CoroutineScope(Dispatchers.Main), SavedStateHandle())
        compose.setContent { YanlisDefteriTheme { SharedPhotosScreen(viewModel, {}, { imports++ }) } }

        compose.onNodeWithText("3 fotoğrafı işle").performClick()
        inbox.offer(SharedContent.Images(sharedUris(2)))
        gate.complete(Unit)
        compose.waitForIdle()

        assertEquals("1 fotoğraf okunamadı, diğerleri sıraya girdi.", ShadowToast.getTextOfLatestToast())
        assertEquals(0, imports)
        compose.onNodeWithText("2 fotoğrafı işle").assertExists()
        assertEquals(1, ShadowToast.shownToastCount())
    }
}
