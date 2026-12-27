package com.yanlisdefteri.app.flow

import android.Manifest
import android.app.Activity
import android.app.Instrumentation
import android.content.Intent
import android.content.pm.PackageManager
import android.provider.Settings
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.test.core.app.ActivityScenario
import androidx.test.espresso.intent.Intents
import androidx.test.espresso.intent.Intents.intending
import androidx.test.espresso.intent.matcher.IntentMatchers.hasAction
import androidx.test.espresso.intent.rule.IntentsRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.yanlisdefteri.app.MainActivity
import com.yanlisdefteri.app.integration.FakeAndroidKeyStore
import com.yanlisdefteri.app.testing.Covers
import com.yanlisdefteri.app.testing.PermissionAnswers
import com.yanlisdefteri.app.testing.ai.AiMode
import com.yanlisdefteri.app.testing.ai.AiReply
import com.yanlisdefteri.app.testing.ai.FakeAiServer
import com.yanlisdefteri.app.testing.shareIntent
import com.yanlisdefteri.app.widget.WidgetDestination
import com.yanlisdefteri.data.db.QuestionStatus
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

// Yanıt gecikmezse sıra, bildirim uyarısı görülmeden biter.
private const val HELD_REPLY_MILLIS = 15_000L

/** Kamera ve bildirim izni aynı akışta reddedilir; izinler hiç verilmemiş olarak başlar. */
@RunWith(AndroidJUnit4::class)
class PermissionDenialFlowTest {
    @get:Rule(order = 0)
    val keyStore = FakeAndroidKeyStore()

    @get:Rule(order = 0)
    val intents = IntentsRule()

    @get:Rule(order = 1)
    val compose = createEmptyComposeRule()

    private val robot by lazy { FlowRobot(compose) }

    @Before
    fun setUp() {
        robot.setUp(allowNotifications = false)
    }

    @After
    fun tearDown() {
        robot.tearDown()
    }

    @Test
    @Covers("AKIS-28")
    fun deniedCameraAndNotificationsSayWhereToAllowThemAndTheAppGoesOn() =
        with(robot) {
            assertDenied(Manifest.permission.CAMERA)
            assertDenied(Manifest.permission.POST_NOTIFICATIONS)
            blockSettings(Settings.ACTION_APPLICATION_DETAILS_SETTINGS)
            blockSettings(Settings.ACTION_APP_NOTIFICATION_SETTINGS)

            denyCamera()

            FakeAiServer(fallback = AiReply(AiMode.DELAYED, delayMillis = HELD_REPLY_MILLIS)).use { server ->
                runBlocking {
                    data.settings.setApiKey(FakeAiServer.KEY)
                    data.settings.setConnection(server.baseUrl, FakeAiServer.MODEL)
                }
                processSharedPhotoWithoutNotifications()
            }
        }

    private fun FlowRobot.denyCamera() {
        val intent = Intent(WidgetDestination.CAMERA.action).setClass(application, MainActivity::class.java)
        ActivityScenario.launch<MainActivity>(intent).use { scenario ->
            deny(scenario, canAskAgain = true)
            see("Sorularının fotoğrafını çekmek için kamera izni gerekiyor.")
            tap("İzin ver")
            deny(scenario, canAskAgain = false)

            see("Kamera izni kapalı. Ayarlarda İzinler bölümünden kamerayı aç.")
            tap("Ayarları aç")
            awaitSettings(Settings.ACTION_APPLICATION_DETAILS_SETTINGS)
            tapDescription("Kapat")
            see("İlk yanlışını ekle")
        }
    }

    private fun FlowRobot.processSharedPhotoWithoutNotifications() {
        val uri = FlowDevice.share(application, oneQuestionPage(application.cacheDir, 0))
        val intent = shareIntent("image/jpeg", listOf(uri)).setClass(application, MainActivity::class.java)
        ActivityScenario.launch<MainActivity>(intent).use { scenario ->
            tap("1 fotoğrafı işle")
            deny(scenario, canAskAgain = false)

            waitFor(hasText("Bildirim kapalı, bitince buradan bakabilirsin.", substring = true))
            tap("Ayarları aç")
            awaitSettings(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
            tap("Sonuçları gör")
            see("1 soru hazır")
            tap("1 soruyu deftere kaydet")
            see("Defter")
            see("1 soru")
            assertEquals(listOf(QuestionStatus.SAVED), created().map { it.status })
        }
    }

    private fun FlowRobot.assertDenied(permission: String) =
        assertEquals(permission, PackageManager.PERMISSION_DENIED, application.checkSelfPermission(permission))

    private fun FlowRobot.deny(
        scenario: ActivityScenario<MainActivity>,
        canAskAgain: Boolean,
    ) {
        waitUntil { PermissionAnswers.isAsked { block -> scenario.onActivity(block) } }
        PermissionAnswers.deny({ block -> scenario.onActivity(block) }, canAskAgain)
        compose.waitForIdle()
    }

    private fun blockSettings(action: String) =
        intending(hasAction(action)).respondWith(Instrumentation.ActivityResult(Activity.RESULT_CANCELED, null))

    private fun FlowRobot.awaitSettings(action: String) =
        waitUntil {
            Intents.getIntents().count { it.action == action } == 1
        }
}
