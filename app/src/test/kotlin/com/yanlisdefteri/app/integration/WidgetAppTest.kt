package com.yanlisdefteri.app.integration

import android.appwidget.AppWidgetManager
import android.content.Intent
import android.view.View
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.yanlisdefteri.app.R
import com.yanlisdefteri.app.testing.Covers
import com.yanlisdefteri.app.widget.ReviewWidgetProvider
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf

private const val HOME = "İlk yanlışını ekle"

/** Ana ekrandaki widget'a gerçekten basılır; çıkan niyetle uygulama açılır. */
@RunWith(AndroidJUnit4::class)
class WidgetAppTest {
    @get:Rule(order = 0)
    val keyStore = FakeAndroidKeyStore()

    @get:Rule(order = 1)
    val compose = createEmptyComposeRule()

    private val app by lazy { RealApp(compose) }

    @After
    fun tearDown() = app.close()

    /** Widget'ı ekrana koyar, sayılar gelince [viewId] öğesine basar. */
    private fun tapWidget(
        viewId: Int,
        shows: String,
    ): Intent {
        val manager = shadowOf(AppWidgetManager.getInstance(app.application))
        val id = manager.createWidget(ReviewWidgetProvider::class.java, R.layout.widget_review)
        ReviewWidgetProvider.requestUpdate(app.application)

        fun area() = manager.getViewFor(id).findViewById<View>(R.id.widget_review_area)
        awaitTrue { area().contentDescription?.contains(shows) == true }
        while (shadowOf(app.application).nextStartedActivity != null) Unit
        check(manager.getViewFor(id).findViewById<View>(viewId).performClick())
        shadowOf(android.os.Looper.getMainLooper()).idle()
        return checkNotNull(shadowOf(app.application).nextStartedActivity)
    }

    private fun seedDueQuestion() {
        app.seedNotebook()
        app.clock.moveTo("2026-12-24")
    }

    private fun assertCardMode() {
        app.waitFor("1 / 2")
        compose.onNodeWithText("Çözdüm").assertExists()
    }

    @Test
    @Covers("WID-01")
    fun todaysReviewOpensCardModeFromAClosedApp() {
        seedDueQuestion()
        val intent = tapWidget(R.id.widget_review_area, "Bugünkü tekrar")

        app.open(intent)

        assertCardMode()
    }

    @Test
    @Covers("WID-01")
    fun todaysReviewOpensCardModeOverAnOpenScreen() {
        seedDueQuestion()
        val intent = tapWidget(R.id.widget_review_area, "Bugünkü tekrar")
        app.launch()
        app.openSettings()

        app.onActivity { InstrumentationRegistry.getInstrumentation().callActivityOnNewIntent(it, intent) }

        assertCardMode()
    }

    // Çekim ekranı henüz kayıtlı olmadığından kamera düğmesi ana ekranı açar; WID-02 karşılanmış sayılmaz.
    @Test
    fun cameraButtonOpensHomeUntilTheCameraScreenExists() {
        val intent = tapWidget(R.id.widget_camera, "Defterin boş")
        assertEquals("com.yanlisdefteri.app.action.OPEN_CAMERA", intent.action)

        app.open(intent)

        app.waitFor(HOME)
    }
}
