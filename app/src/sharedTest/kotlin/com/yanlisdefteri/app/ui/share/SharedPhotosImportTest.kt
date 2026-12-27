package com.yanlisdefteri.app.ui.share

import androidx.lifecycle.SavedStateHandle
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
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
import com.yanlisdefteri.app.testing.sharedUris
import com.yanlisdefteri.app.ui.theme.YanlisDefteriTheme
import com.yanlisdefteri.core.model.Subject
import com.yanlisdefteri.data.db.PhotoSource
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.io.IOException

@RunWith(AndroidJUnit4::class)
class SharedPhotosImportTest {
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

    @Test
    fun importPassesPhotosAndSubjectThenLeaves() {
        show(images(3))

        compose.onNodeWithText("Matematik").performScrollTo().performClick()
        button("3 fotoğrafı işle").performClick()
        compose.waitForIdle()

        assertEquals(listOf(sharedUris(3) to Subject.MATH), intake.calls.map { it.images to it.subject })
        assertEquals(PhotoSource.SHARE, intake.calls.single().source)
        assertEquals(1, imports)
    }

    @Test
    fun withoutSubjectChoiceNoSubjectIsSent() {
        show(images(1))

        button("1 fotoğrafı işle").performClick()
        compose.waitForIdle()

        assertNull(intake.calls.single().subject)
    }

    @Test
    fun runningImportDisablesButtonAndAddsOnce() {
        intake.gate = CompletableDeferred()
        val viewModel = show(images(2))

        button("2 fotoğrafı işle").performClick()
        button("2 fotoğrafı işle").assertIsNotEnabled()
        compose.runOnIdle {
            viewModel.onImport()
            viewModel.onSubjectSelected(Subject.ENGLISH)
        }

        assertEquals(1, intake.calls.size)
        assertNull(viewModel.state.value.subject)
        compose.runOnIdle { intake.gate?.complete(Unit) }
        compose.waitForIdle()
        assertEquals(1, imports)
    }

    @Test
    fun allUnreadableStaysAndExplains() {
        intake.unreadable = 2
        show(images(2))

        button("2 fotoğrafı işle").performClick()

        compose.onNodeWithText("Fotoğrafların hiçbiri okunamadı. Fotoğrafları yeniden paylaş.").assertIsDisplayed()
        button("2 fotoğrafı işle").assertIsEnabled()
        assertEquals(0, imports)
    }

    @Test
    fun saveFailureStaysAndCanBeRetried() {
        intake.failure = IOException("disk dolu")
        show(images(1))

        button("1 fotoğrafı işle").performClick()
        compose.onNodeWithText("Fotoğraflar kaydedilemedi. Telefonda yer açıp yeniden dene.").assertIsDisplayed()

        intake.failure = null
        button("1 fotoğrafı işle").performClick()
        compose.waitForIdle()
        assertEquals(1, imports)
    }

    @Test
    fun backQueuesNothing() {
        show(images(3))

        compose.onNodeWithContentDescription("Geri").performClick()

        assertEquals(1, backs)
        assertEquals(0, intake.calls.size)
    }
}
