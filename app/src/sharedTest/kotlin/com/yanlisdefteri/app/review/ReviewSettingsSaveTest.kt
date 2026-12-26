package com.yanlisdefteri.app.review

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.yanlisdefteri.app.ui.theme.YanlisDefteriTheme
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.flow
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ReviewSettingsSaveTest : ReviewSettingsTestBase() {
    @Test
    fun failedSaveStaysOnScreen() {
        gateway.failWrites = true
        show()

        compose.onNodeWithText("Kaydet").performClick()

        waitFor("Ayar kaydedilemedi. Yeniden kaydet.")
        compose.onNodeWithText("Kaydet").assertIsEnabled()
        assertEquals(0, closed)
        assertEquals(0, rescheduled)
    }

    @Test
    fun doubleTapSavesOnce() {
        val gate = CompletableDeferred<Unit>().also { gateway.writeGate = it }
        show()

        compose.onNodeWithText("Kaydet").performClick()
        compose.onNodeWithText("Kaydet").assertIsNotEnabled().performClick()
        compose.runOnIdle { gate.complete(Unit) }

        compose.waitUntil(5_000) { closed == 1 }
        assertEquals(1, gateway.saves.size)
    }

    @Test
    fun permissionResultWhileLoadingIsAppliedLater() {
        gateway.settings.value = gateway.settings.value.copy(reminderEnabled = false)
        val gate = CompletableDeferred<Unit>()
        val slow =
            object : ReviewSettingsGateway by gateway {
                override val settings = flow {
                    gate.await()
                    emit(gateway.settings.value)
                }
            }
        val viewModel = ReviewSettingsViewModel(SavedStateHandle(), slow) {}
        compose.setContent { YanlisDefteriTheme { destination(viewModel)() } }

        compose.runOnIdle {
            viewModel.setReminderEnabled(true)
            gate.complete(Unit)
        }

        waitFor("Günde")
        compose.onNodeWithText("Günlük bildirim").assertIsOn()
    }

    @Test
    fun saveAsksForMissingPermissionThenSaves() {
        allowed = false
        show()

        compose.onNodeWithText("Kaydet").performClick()

        compose.waitUntil(5_000) { closed == 1 }
        assertEquals(1, requests)
        assertEquals(true, gateway.saves.single().reminderEnabled)
    }

    @Test
    fun deniedOnSaveKeepsWarningAndSecondSaveGoesThrough() {
        allowed = false
        grantOnRequest = false
        show()

        compose.onNodeWithText("Kaydet").performClick()

        compose.onNodeWithText("Günlük bildirim").assertIsOn()
        compose.onNodeWithText("Ayarları aç").assertIsDisplayed()
        assertEquals(emptyList<ReviewSettings>(), gateway.saves)
        compose.onNodeWithText("Kaydet").performClick()
        compose.waitUntil(5_000) { closed == 1 }
        assertEquals(1, requests)
        assertEquals(1, gateway.saves.size)
    }

    @Test
    fun schedulerFailureSaysSettingWasSaved() {
        var fail = true
        val viewModel = ReviewSettingsViewModel(SavedStateHandle(), gateway) { if (fail) error("kurulamadı") }
        compose.setContent { YanlisDefteriTheme { destination(viewModel)() } }
        waitFor("Günde")

        compose.onNodeWithText("Kaydet").performClick()

        val message = "Ayar kaydedildi, bildirim kurulamadı. Yeniden kaydet."
        waitFor(message)
        compose
            .onNodeWithText(message)
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.LiveRegion, LiveRegionMode.Polite))
        compose.onNodeWithText("Ayar kaydedilemedi. Yeniden kaydet.").assertDoesNotExist()
        assertEquals(1, gateway.saves.size)
        assertEquals(0, closed)
        fail = false
        compose.onNodeWithText("Kaydet").performClick()
        compose.waitUntil(5_000) { closed == 1 }
    }

    @Test
    fun settingsSaveFailureIsAnnounced() {
        gateway.failWrites = true
        show()

        compose.onNodeWithText("Kaydet").performClick()

        waitFor("Ayar kaydedilemedi. Yeniden kaydet.")
        compose
            .onNodeWithText("Ayar kaydedilemedi. Yeniden kaydet.")
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.LiveRegion, LiveRegionMode.Polite))
    }

    // Geri ile çıkılan ekran geçiş boyunca ekranda kalır ama artık RESUMED değildir.
    @Test
    fun saveResultDoesNotCloseAScreenThatIsNoLongerResumed() {
        lateinit var lifecycle: LifecycleRegistry
        val owner =
            object : LifecycleOwner {
                override val lifecycle: Lifecycle get() = lifecycle
            }
        compose.runOnUiThread {
            lifecycle = LifecycleRegistry(owner)
            lifecycle.currentState = Lifecycle.State.RESUMED
        }
        val viewModel = model()
        compose.setContent {
            CompositionLocalProvider(LocalLifecycleOwner provides owner) { YanlisDefteriTheme { destination(viewModel)() } }
        }
        waitFor("Günde")
        compose.runOnUiThread { lifecycle.currentState = Lifecycle.State.STARTED }

        compose.runOnUiThread { viewModel.save() }
        compose.waitForIdle()
        assertEquals(0, closed)
        compose.runOnUiThread { lifecycle.currentState = Lifecycle.State.RESUMED }

        compose.waitUntil(5_000) { closed == 1 }
    }
}
