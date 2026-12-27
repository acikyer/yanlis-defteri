package com.yanlisdefteri.app.e2e

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Intent
import android.content.pm.ActivityInfo
import android.os.Looper
import android.view.View
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.yanlisdefteri.app.MainActivity
import com.yanlisdefteri.app.R
import com.yanlisdefteri.app.testing.Covers
import com.yanlisdefteri.app.testing.seed.Seed
import com.yanlisdefteri.app.testing.seed.Seeded
import com.yanlisdefteri.app.widget.ReviewWidgetProvider
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf

/** Ana ekrandaki widget'a gerçekten basılır; çıkan niyetle uygulama açılır. */
@RunWith(AndroidJUnit4::class)
@Seeded(Seed.EMPTY)
class WidgetE2eTest : SettingsE2eBase() {
    private var opened: ActivityScenario<MainActivity>? = null

    @After
    fun closeOpened() {
        opened?.close()
        // Widget izleme işi sonraki teste hata taşımasın.
        application.onTerminate()
    }

    private fun open(intent: Intent) {
        opened = ActivityScenario.launch(intent)
    }

    /** Widget'ı ekrana koyar, sayılar gelince [viewId] öğesine basar. */
    private fun tapWidget(
        viewId: Int,
        shows: String,
    ): Intent {
        val manager = shadowOf(AppWidgetManager.getInstance(application))
        val id = manager.createWidget(ReviewWidgetProvider::class.java, R.layout.widget_review)
        ReviewWidgetProvider.requestUpdate(application)

        fun area() = manager.getViewFor(id).findViewById<View>(R.id.widget_review_area)
        waitUntil {
            shadowOf(Looper.getMainLooper()).idle()
            area().contentDescription?.contains(shows) == true
        }
        while (shadowOf(application).nextStartedActivity != null) Unit
        check(manager.getViewFor(id).findViewById<View>(viewId).performClick())
        shadowOf(Looper.getMainLooper()).idle()
        return checkNotNull(shadowOf(application).nextStartedActivity)
    }

    // Açık etkinliğin yeniden kullanılması bu bayraklara ve singleTop'a bağlıdır; gerçek teslim cihaz testindedir.
    private fun assertReusesOpenActivity(intent: Intent) {
        val flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
        assertEquals(flags, intent.flags and flags)
        val activity = application.packageManager.getActivityInfo(ComponentName(application, MainActivity::class.java), 0)
        assertEquals(ActivityInfo.LAUNCH_SINGLE_TASK, activity.launchMode)
    }

    private fun seedDueQuestion() {
        // Tekrar dün yapılmış olsun ki bugün iki soru beklesin.
        app.seedNotebook(reviewedOn = app.today.minusDays(1))
    }

    private fun assertCardMode() {
        waitText("1 / 2")
        compose.onNodeWithText("Çözdüm").assertExists()
    }

    @Test
    @Covers("WID-01")
    fun todaysReviewOpensCardModeFromAClosedApp() {
        seedDueQuestion()
        val intent = tapWidget(R.id.widget_review_area, "Bugünkü tekrar")

        open(intent)

        assertCardMode()
    }

    @Test
    @Covers("WID-01")
    fun todaysReviewOpensCardModeOverAnOpenScreen() {
        seedDueQuestion()
        val intent = tapWidget(R.id.widget_review_area, "Bugünkü tekrar")
        open(Intent(application, MainActivity::class.java))
        await(hasContentDescription("Ayarlar"))
        openSettings()
        assertReusesOpenActivity(intent)

        checkNotNull(opened).onActivity {
            val launched = it.intent
            InstrumentationRegistry.getInstrumentation().callActivityOnNewIntent(it, intent)
            // ActivityScenario etkinliği açılış niyetiyle tanır; değişirse kapanışı göremeyip takılır.
            it.intent = launched
        }
        compose.waitForIdle()

        assertCardMode()
    }

    @Test
    @Covers("WID-02")
    fun cameraButtonOpensTheCameraScreen() {
        val intent = tapWidget(R.id.widget_camera, "Defterin boş")
        assertEquals("com.yanlisdefteri.app.action.OPEN_CAMERA", intent.action)

        open(intent)

        waitText("Sorularının fotoğrafını çekmek için kamera izni gerekiyor.")
    }
}
