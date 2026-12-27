package com.yanlisdefteri.app.ui.settings

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import androidx.activity.ComponentActivity
import androidx.activity.ComponentDialog
import androidx.activity.compose.LocalActivityResultRegistryOwner
import androidx.activity.compose.setContent
import androidx.activity.result.ActivityResultRegistry
import androidx.activity.result.ActivityResultRegistryOwner
import androidx.activity.result.contract.ActivityResultContract
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextReplacement
import androidx.core.app.ActivityOptionsCompat
import androidx.lifecycle.Lifecycle
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.rememberNavController
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.yanlisdefteri.app.settings.ConnectionSettings
import com.yanlisdefteri.app.ui.navigation.SettingsRoute
import com.yanlisdefteri.app.ui.theme.YanlisDefteriTheme
import com.yanlisdefteri.data.settings.ThemeMode
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.shadows.ShadowDialog
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset

@RunWith(AndroidJUnit4::class)
class SettingsDestinationTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private val store = FakeConnectionStore(StoredConnection)
    private val preference = FakeThemePreference()
    private val gateway = FakeBackupGateway()
    private val links = mutableListOf<String>()
    private val picker = FakePicker()
    private val dependencies =
        SettingsDependencies(
            store,
            FakeConnectionTester(),
            preference,
            gateway,
            CoroutineScope(Dispatchers.Main.immediate),
            Clock.fixed(Instant.parse("2026-12-26T10:00:00Z"), ZoneOffset.UTC),
        )

    private class FakePicker : ActivityResultRegistry() {
        var result: Uri? = null
        var missing = false
        val inputs = mutableListOf<Any?>()

        override fun <I, O> onLaunch(
            requestCode: Int,
            contract: ActivityResultContract<I, O>,
            input: I,
            options: ActivityOptionsCompat?,
        ) {
            if (missing) throw ActivityNotFoundException("yok")
            inputs += input
            val uri = result
            val code = if (uri == null) Activity.RESULT_CANCELED else Activity.RESULT_OK
            dispatchResult(requestCode, code, Intent().setData(uri))
        }
    }

    @Composable
    private fun Host(content: @Composable () -> Unit) {
        val owner =
            object : ActivityResultRegistryOwner {
                override val activityResultRegistry: ActivityResultRegistry = picker
            }
        CompositionLocalProvider(LocalActivityResultRegistryOwner provides owner) {
            YanlisDefteriTheme { content() }
        }
    }

    private val destination: @Composable () -> Unit = {
        Host {
            val navController = rememberNavController()
            NavHost(navController, startDestination = SettingsRoute) {
                settingsScreen(
                    dependencies,
                    SettingsLinks({ links += "back" }, { links += "goal" }, { links += "reports" }, { links += "layout" }),
                ) { SettingsSubtitles(goal = "Günde 10 soru") }
            }
        }
    }

    // Kuralın setContent'i içeriği sarar; yeniden oluşturmada durum ancak aynı çağrıyla geri gelir.
    private fun show() {
        compose.activityRule.scenario.onActivity { it.setContent { destination() } }
        compose.waitForIdle()
    }

    private fun tap(text: String) = compose.onNodeWithText(text).performScrollTo().performClick()

    private fun typeModel(value: String) = compose.onNode(hasSetTextAction() and hasText("Model")).performTextReplacement(value)

    @Test
    fun routeShowsStoredValuesAndWiresLinks() {
        show()

        compose.onNodeWithText(TEST_URL).assertIsDisplayed()
        compose.onNodeWithText("Günde 10 soru").assertExists()
        compose.onNodeWithContentDescription("Geri").performClick()
        listOf("A4 düzeni", "Tekrar hedefi", "Haftalık karneler", "Koyu").forEach { tap(it) }

        assertEquals(listOf("back", "layout", "goal", "reports"), links)
        assertEquals(ThemeMode.DARK, preference.mode.value)
        tap("Dene")
        compose.onNodeWithText("Bağlantı çalışıyor").assertExists()
    }

    @Test
    fun pausingWhileTypingSavesNothing() {
        show()

        typeModel("duraklama")
        compose.mainClock.advanceTimeBy(5_000)
        compose.waitForIdle()

        assertTrue(store.saves.isEmpty())
    }

    @Test
    fun goingToBackgroundSavesPendingChange() {
        show()
        typeModel("arkaplan")

        compose.activityRule.scenario.moveToState(Lifecycle.State.CREATED)

        assertEquals(listOf("arkaplan"), store.saves.map { it.model })
    }

    @Test
    fun leavingTheScreenSavesPendingChange() {
        show()
        typeModel("cikis")

        compose.activityRule.scenario.onActivity { it.setContent {} }
        compose.waitForIdle()

        assertEquals(listOf("cikis"), store.saves.map { it.model })
    }

    @Test
    fun cancelledPickersDoNothing() {
        show()

        tap("Yedek al")
        tap("Yedekten geri yükle")

        assertEquals("yanlis-defteri-2026-12-26.zip", picker.inputs.first())
        assertEquals(2, picker.inputs.size)
        assertTrue(gateway.created.isEmpty() && gateway.restored.isEmpty())
        compose.onNodeWithText("Tamam").assertDoesNotExist()
    }

    @Test
    fun missingFileAppIsSaidInsteadOfCrashing() {
        show()
        picker.missing = true
        val message = "Dosya seçecek bir uygulama bulunamadı."

        listOf("Yedek al", "Yedekten geri yükle").forEach {
            tap(it)
            compose.onNodeWithText(message).performScrollTo().assertIsDisplayed()
        }
        picker.missing = false
        tap("Yedek al")

        compose.onNodeWithText(message).assertDoesNotExist()
    }

    @Test
    fun backupRunsIntoResultDialog() {
        show()
        picker.result = Uri.parse("content://ornek.test/yedek")

        tap("Yedek al")

        assertEquals(listOf(picker.result), gateway.created)
        compose.onNodeWithText("Yedek alındı").assertIsDisplayed()
    }

    @Test
    fun restoreSurvivesRotationBlocksBackAndReloadsFields() {
        show()
        picker.result = Uri.parse("content://ornek.test/yedek")
        val gate = CompletableDeferred<Unit>().also { gateway.gate = it }

        tap("Yedekten geri yükle")
        compose.onNodeWithText("Geri yükle").performClick()
        compose.waitForIdle()
        pressBackOnDialog()
        compose.onNodeWithText("Geri yükleniyor").assertIsDisplayed()

        compose.activityRule.scenario.recreate()
        show()
        compose.onNodeWithText("Geri yükleniyor").assertIsDisplayed()

        store.data.value = ConnectionSettings(model = "yedekteki-model")
        compose.runOnUiThread { gate.complete(Unit) }

        compose.onNodeWithText("Geri yüklendi").assertIsDisplayed()
        compose.onNodeWithText("Tamam").performClick()
        compose.onNodeWithText("yedekteki-model").assertExists()
        assertEquals(0, gateway.cancelled)
        assertEquals("yedekteki-model", store.data.value.model)
    }

    @Test
    fun loadFailureCanBeRetriedFromTheScreen() {
        store.failLoad = true
        show()
        compose.onNodeWithText(TEST_URL).assertDoesNotExist()

        store.failLoad = false
        tap("Yeniden dene")

        compose.onNodeWithText(TEST_URL).assertExists()
        assertTrue(store.saves.isEmpty())
    }

    @Test
    fun backupFinishingAfterTheScreenClosedIsShownOnReturn() {
        show()
        picker.result = Uri.parse("content://ornek.test/yedek")
        val gate = CompletableDeferred<Unit>().also { gateway.gate = it }
        tap("Yedek al")

        compose.activityRule.scenario.onActivity { it.setContent {} }
        compose.waitForIdle()
        compose.runOnUiThread { gate.complete(Unit) }
        show()

        compose.onNodeWithText("Yedek alındı").assertIsDisplayed()
    }

    @Test
    fun backOnBackupProgressCancelsIt() {
        show()
        picker.result = Uri.parse("content://ornek.test/yedek")
        gateway.gate = CompletableDeferred()

        tap("Yedek al")
        compose.onNodeWithText("Yedek alınıyor").assertIsDisplayed()
        pressBackOnDialog()

        compose.onNodeWithText("Yedek alınıyor").assertDoesNotExist()
        assertEquals(1, gateway.cancelled)
    }

    private fun pressBackOnDialog() {
        compose.runOnUiThread { (ShadowDialog.getLatestDialog() as ComponentDialog).onBackPressedDispatcher.onBackPressed() }
        compose.waitForIdle()
    }
}
