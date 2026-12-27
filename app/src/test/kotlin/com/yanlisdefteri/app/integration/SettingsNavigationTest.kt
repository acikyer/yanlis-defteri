package com.yanlisdefteri.app.integration

import android.Manifest
import android.content.Intent
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.work.testing.WorkManagerTestInitHelper
import com.yanlisdefteri.app.MainActivity
import com.yanlisdefteri.app.YanlisDefteriApplication
import com.yanlisdefteri.app.widget.WidgetDestination
import com.yanlisdefteri.app.widget.widgetPendingIntent
import com.yanlisdefteri.data.settings.ThemeMode
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf

private const val WAIT_MS = 10_000L
private const val HOME = "İlk yanlışını ekle"
private const val SHUTTER = "Fotoğraf çek"

/** Gerçek etkinlik ve gezinme grafiğinde ayarlar, karne ve widget yolları. */
@RunWith(AndroidJUnit4::class)
class SettingsNavigationTest {
    @get:Rule(order = 0)
    val keyStore = FakeAndroidKeyStore()

    @get:Rule(order = 1)
    val compose = createEmptyComposeRule()

    private val application = ApplicationProvider.getApplicationContext<YanlisDefteriApplication>()

    @Before
    fun setUp() = WorkManagerTestInitHelper.initializeTestWorkManager(application)

    private fun plain() = Intent(application, MainActivity::class.java)

    private fun widget(destination: WidgetDestination) = shadowOf(widgetPendingIntent(application, destination)).savedIntent

    private fun launch(
        intent: Intent = plain(),
        steps: (ActivityScenario<MainActivity>) -> Unit,
    ) = ActivityScenario.launch<MainActivity>(intent).use(steps)

    private fun ActivityScenario<MainActivity>.tap(destination: WidgetDestination) {
        onActivity {
            val launched = it.intent
            InstrumentationRegistry.getInstrumentation().callActivityOnNewIntent(it, widget(destination))
            // ActivityScenario etkinliği başlatıldığı niyetle tanır; değişirse kapanışını göremez.
            it.intent = launched
        }
        compose.waitForIdle()
    }

    private fun ActivityScenario<MainActivity>.back() {
        onActivity { it.onBackPressedDispatcher.onBackPressed() }
        compose.waitForIdle()
    }

    private fun ActivityScenario<MainActivity>.pickerAction(): String? {
        compose.waitForIdle()
        var action: String? = null
        onActivity { action = shadowOf(it).nextStartedActivityForResult?.intent?.action }
        return action
    }

    private fun await(matcher: androidx.compose.ui.test.SemanticsMatcher) =
        compose.waitUntil(WAIT_MS) {
            InstrumentationRegistry.getInstrumentation().waitForIdleSync()
            compose.onAllNodes(matcher).fetchSemanticsNodes().isNotEmpty()
        }

    private fun waitFor(text: String) = await(hasText(text))

    private fun click(text: String) = compose.onNodeWithText(text).performScrollTo().performClick()

    private fun openSettings() {
        await(hasContentDescription("Ayarlar"))
        compose.onNodeWithContentDescription("Ayarlar").performClick()
        waitFor("Yapay zekâ bağlantısı")
    }

    @Test
    fun everySettingsRowReturnsToSettingsAndThenHome() =
        launch { scenario ->
            openSettings()
            waitFor("Günde 10 soru, bildirim 18.00")
            waitFor("İki sütun, karekod açık")

            click("A4 düzeni")
            waitFor("Kâğıt ayarları")
            scenario.back()
            waitFor("Yapay zekâ bağlantısı")

            click("Tekrar hedefi")
            waitFor("Günde")
            scenario.back()
            waitFor("Yapay zekâ bağlantısı")

            click("Haftalık karneler")
            waitFor("Henüz karne yok")
            scenario.back()
            waitFor("Yapay zekâ bağlantısı")

            // Yedek satırları sistemin dosya seçicisini açar; ekran ayarlarda kalır.
            click("Yedek al")
            assertEquals(Intent.ACTION_CREATE_DOCUMENT, scenario.pickerAction())
            click("Yedekten geri yükle")
            assertEquals(Intent.ACTION_OPEN_DOCUMENT, scenario.pickerAction())
            waitFor("Yapay zekâ bağlantısı")

            scenario.back()
            waitFor(HOME)
        }

    private fun doubleTapBack() {
        val node = compose.onNodeWithContentDescription("Geri").fetchSemanticsNode()
        val back = checkNotNull(node.config[SemanticsActions.OnClick].action)
        compose.runOnUiThread {
            back()
            back()
        }
        compose.waitForIdle()
    }

    @Test
    fun doubleTappedBackClosesOnlyOneScreen() =
        launch {
            openSettings()
            click("Haftalık karneler")
            waitFor("Henüz karne yok")

            doubleTapBack()
            waitFor("Yapay zekâ bağlantısı")

            doubleTapBack()
            waitFor(HOME)
        }

    @Test
    fun weakTopicOfAReportOpensItsNotebook() {
        runBlocking { application.container.data.addQuestion("mat.uslu-ifadeler") }
        launch {
            await(hasContentDescription("Ayarlar"))
            compose.onNodeWithContentDescription("Ayarlar").performClick()
            click("Haftalık karneler")
            await(hasContentDescription("1 yanlış", substring = true))
            compose.onNodeWithContentDescription("1 yanlış", substring = true).performClick()
            await(hasContentDescription("Üslü", substring = true))

            compose.onNodeWithContentDescription("Üslü", substring = true).performScrollTo().performClick()

            // Süzülmüş alt başlık defterin konu ile açıldığını gösterir.
            waitFor("1 soru gösteriliyor, toplam 1")
        }
    }

    @Test
    fun coldReviewTapOpensCardsOnceEvenAfterRecreation() =
        launch(widget(WidgetDestination.REVIEW)) { scenario ->
            waitFor("Ana ekrana dön")
            click("Ana ekrana dön")
            waitFor(HOME)

            scenario.recreate()

            waitFor(HOME)
            compose.onNodeWithText("Ana ekrana dön").assertDoesNotExist()
        }

    @Test
    fun warmReviewTapsOpenCardsWithoutStacking() =
        launch { scenario ->
            waitFor(HOME)

            scenario.tap(WidgetDestination.REVIEW)
            scenario.tap(WidgetDestination.REVIEW)

            waitFor("Ana ekrana dön")
            scenario.back()
            waitFor(HOME)
        }

    @Test
    fun coldCameraTapOpensTheCameraOnceEvenAfterRecreation() {
        grantCamera()
        launch(widget(WidgetDestination.CAMERA)) { scenario ->
            await(hasContentDescription(SHUTTER))
            scenario.back()
            waitFor(HOME)

            scenario.recreate()

            waitFor(HOME)
            compose.onNodeWithContentDescription(SHUTTER).assertDoesNotExist()
        }
    }

    @Test
    fun warmCameraTapsOpenOneCameraOverTheCurrentScreen() {
        grantCamera()
        launch { scenario ->
            openSettings()

            scenario.tap(WidgetDestination.CAMERA)
            scenario.tap(WidgetDestination.CAMERA)

            await(hasContentDescription(SHUTTER))
            scenario.back()
            waitFor("Yapay zekâ bağlantısı")
        }
    }

    private fun grantCamera() = shadowOf(application).grantPermissions(Manifest.permission.CAMERA)

    @Test
    fun themeComesBackWithARestoredBackup() {
        val dependencies = application.container.settingsDependencies
        val data = application.container.data
        runBlocking {
            dependencies.themePreference.setMode(ThemeMode.DARK)
            val archive = java.io.ByteArrayOutputStream()
            data.backup.export(archive)
            dependencies.themePreference.setMode(ThemeMode.LIGHT)
            data.backup.restore(archive.toByteArray().inputStream())
        }
        launch {
            openSettings()
            await(hasText("Koyu"))
            compose.onNodeWithText("Koyu").assertIsSelected()
        }
    }
}
