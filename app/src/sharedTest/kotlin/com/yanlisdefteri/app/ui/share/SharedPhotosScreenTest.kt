package com.yanlisdefteri.app.ui.share

import androidx.lifecycle.SavedStateHandle
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.isSelected
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.yanlisdefteri.app.share.SharedContent
import com.yanlisdefteri.app.share.SharedInbox
import com.yanlisdefteri.app.testing.FakeIntake
import com.yanlisdefteri.app.testing.inboxWith
import com.yanlisdefteri.app.testing.offer
import com.yanlisdefteri.app.testing.sharedUris
import com.yanlisdefteri.app.ui.theme.YanlisDefteriTheme
import com.yanlisdefteri.core.model.Subject
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class SharedPhotosScreenTest {
    @get:Rule
    val compose = createComposeRule()

    private val intake = FakeIntake()
    private var backs = 0
    private var imports = 0

    private fun show(inbox: SharedInbox): SharedPhotosViewModel {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
        val viewModel = SharedPhotosViewModel(inbox, intake, scope, SavedStateHandle())
        compose.setContent {
            YanlisDefteriTheme {
                SharedPhotosScreen(viewModel, onBack = { backs++ }, onImported = { imports++ })
            }
        }
        return viewModel
    }

    private fun images(
        count: Int,
        source: String? = null,
    ) = inboxWith(SharedContent.Images(sharedUris(count), source))

    private fun button(text: String) = compose.onNodeWithText(text)

    private fun count(description: String): Int =
        compose
            .onAllNodes(androidx.compose.ui.test.hasContentDescription(description))
            .fetchSemanticsNodes()
            .size

    private companion object {
        const val TIMEOUT_MS = 5_000L
    }

    @Test
    fun onePhotoFromUnknownAppUsesFallbackSubtitle() {
        show(images(1))

        compose.onNodeWithText("1 fotoğraf geldi").assertIsDisplayed()
        compose.onNodeWithText("Başka uygulamadan paylaşıldı").assertIsDisplayed()
        button("1 fotoğrafı işle").assertIsEnabled()
    }

    @Test
    fun sourceNameGetsTurkishSuffix() {
        show(images(3, "WhatsApp"))

        compose.onNodeWithText("WhatsApp’tan paylaşıldı").assertIsDisplayed()
    }

    @Test
    fun manyPhotosShowOnlyThreeCards() {
        show(images(12))

        compose.onNodeWithText("12 fotoğraf geldi").assertIsDisplayed()
        button("12 fotoğrafı işle").assertIsDisplayed()
        // Açılamayan üç görsel arka planda ayrı ayrı yer tutucuya döner; bitiş sırası belli değildir.
        compose.waitUntil(TIMEOUT_MS) { (1..3).all { count("Gelen fotoğraf $it açılamadı") == 1 } }
        compose.onNodeWithContentDescription("Gelen fotoğraf 1 açılamadı").assertExists()
        assertEquals(0, count("Gelen fotoğraf 4 açılamadı") + count("Gelen fotoğraf 4"))
    }

    @Test
    fun subjectChipsKeepExactlyOneSelection() {
        show(images(2))

        compose.onNodeWithText("Kendisi bulsun").assertIsSelected()
        Subject.entries.forEach { compose.onNodeWithText(it.shortName).performScrollTo().assertIsNotSelected() }
        compose.onNodeWithText("Fen").performScrollTo().performClick().assertIsSelected()
        compose.onAllNodes(isSelected()).assertCountEquals(1)
        compose.onNodeWithText("Kendisi bulsun").performScrollTo().performClick().assertIsSelected()
        compose.onAllNodes(isSelected()).assertCountEquals(1)
    }

    @Test
    fun emptyInboxShowsEmptyState() {
        show(SharedInbox(com.yanlisdefteri.app.share.ShareIntentParser("com.yanlisdefteri.app") { null }))

        compose.onNodeWithText("Paylaşılan fotoğraf yok").assertIsDisplayed()
        compose.onNodeWithContentDescription("Geri").performClick()
        assertEquals(1, backs)
    }

    @Test
    fun unreadableOldPhotosAreCountedWhenNewOnesArrive() {
        intake.failure = SecurityException()
        val inbox = images(2)
        show(inbox)
        button("2 fotoğrafı işle").performClick()
        compose.waitForIdle()

        compose.runOnUiThread { inbox.offer(SharedContent.Images(sharedUris(3))) }
        compose.waitForIdle()

        compose.onNodeWithText("3 fotoğraf geldi").assertIsDisplayed()
        compose.onNodeWithText("Önceki 2 fotoğraf okunamadı. Onları yeniden paylaş.").assertIsDisplayed()
    }
}
