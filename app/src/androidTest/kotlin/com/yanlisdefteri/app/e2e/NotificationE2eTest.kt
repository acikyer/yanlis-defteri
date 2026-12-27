package com.yanlisdefteri.app.e2e

import android.Manifest
import android.app.Activity
import android.app.Instrumentation
import android.app.NotificationManager
import android.content.Intent
import android.content.pm.PackageManager
import android.provider.Settings
import android.view.View
import android.widget.FrameLayout
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.test.core.app.ActivityScenario
import androidx.test.espresso.intent.Intents.intended
import androidx.test.espresso.intent.Intents.intending
import androidx.test.espresso.intent.matcher.IntentMatchers.hasAction
import androidx.test.espresso.intent.matcher.IntentMatchers.hasExtra
import androidx.test.espresso.intent.rule.IntentsRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.work.WorkInfo
import androidx.work.WorkManager
import com.yanlisdefteri.app.MainActivity
import com.yanlisdefteri.app.R
import com.yanlisdefteri.app.e2e.processing.ProcessingPages
import com.yanlisdefteri.app.flow.FlowDevice
import com.yanlisdefteri.app.flow.FlowRobot
import com.yanlisdefteri.app.flow.see
import com.yanlisdefteri.app.flow.tap
import com.yanlisdefteri.app.flow.tapDescription
import com.yanlisdefteri.app.flow.waitFor
import com.yanlisdefteri.app.flow.waitUntil
import com.yanlisdefteri.app.review.reminder.REMINDER_WORK
import com.yanlisdefteri.app.review.reminder.showReviewNotification
import com.yanlisdefteri.app.testing.Covers
import com.yanlisdefteri.app.testing.ai.AiMode
import com.yanlisdefteri.app.testing.ai.AiReply
import com.yanlisdefteri.app.testing.ai.FakeAiServer
import com.yanlisdefteri.app.testing.samples.SampleNotebook
import com.yanlisdefteri.app.testing.seed.SampleSeeder
import com.yanlisdefteri.app.testing.seed.ShiftedClock
import com.yanlisdefteri.app.testing.system.NotificationShade
import com.yanlisdefteri.app.testing.system.PermissionDialog
import com.yanlisdefteri.app.testing.system.device
import com.yanlisdefteri.app.testing.system.grantOnDevice
import com.yanlisdefteri.app.widget.WidgetSize
import com.yanlisdefteri.app.widget.WidgetState
import com.yanlisdefteri.app.widget.widgetViews
import com.yanlisdefteri.data.DataContainer
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.hamcrest.Matchers.allOf
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.time.LocalDate

private const val RESULTS_SUBTITLE = "Dokunup kontrol edebilirsin"
private const val CARD_HINT = "Kâğıtta çöz, sonra kaydır ya da dokun"
private const val LATE_REPLY_MILLIS = 20_000L
private const val GOAL = 10

/** Bildirim, widget, bildirim izni ve yeniden başlatma hazırlığı. */
@RunWith(AndroidJUnit4::class)
class NotificationE2eTest {
    @get:Rule(order = 0)
    val intents = IntentsRule()

    @get:Rule(order = 1)
    val compose = createEmptyComposeRule()

    private val robot by lazy { FlowRobot(compose) }
    private val pages by lazy { ProcessingPages(File(robot.application.cacheDir, "e2e-notification-pages")) }

    // İzin testi izin verilmeden başlamalıdır; kurulumun geri kalanını her test kendisi seçer.
    @Before
    fun awaitStartup() {
        runBlocking { robot.application.startup.join() }
    }

    @After
    fun tearDown() {
        try {
            NotificationShade.close()
            robot.closeActivities()
            robot.tearDown()
        } finally {
            robot.application.getSystemService(NotificationManager::class.java).cancelAll()
            pages.delete()
        }
    }

    @Test
    @Covers("BIL-01")
    fun readyNotificationOpensResultsWhileClosedAndInTheBackground() =
        with(robot) {
            robot.setUp()
            val title = readyTitle()
            enqueue(pages.question(0))
            awaitNotification(title)

            tapNotification(title)

            see(RESULTS_SUBTITLE)
            tapDescription("Geri")
            waitFor(hasContentDescription("Ayarlar"))
            device.pressHome()
            enqueue(pages.question(1))
            awaitNotification(title)

            tapNotification(title)

            see("2 soru hazır")
            see(RESULTS_SUBTITLE)
        }

    @Test
    @Covers("BIL-02")
    fun reviewNotificationOpensCardMode() =
        with(robot) {
            robot.setUp()
            val due = seedDueQuestions()
            val title = application.getString(R.string.reminder_title, due)
            showReviewNotification(application, due, GOAL, 0)
            awaitNotification(title)

            tapNotification(title)

            see(CARD_HINT)
        }

    @Test
    @Covers("AKIS-34")
    fun resultNotificationAndWidgetOpenTheRightScreenWithoutAnOpenActivity() =
        with(robot) {
            // İzin verilmeden kameraya geçiş izin penceresi açar.
            grantOnDevice(Manifest.permission.CAMERA)
            robot.setUp()
            enqueue(pages.question())
            awaitNotification(readyTitle())

            tapNotification(readyTitle())
            see(RESULTS_SUBTITLE)
            closeActivities()
            // Sonra doldurulur: örnek sorular açık partiye katılıp bildirimdeki sayıyı değiştirmesin.
            val due = seedDueQuestions()

            tapWidget(due, R.id.widget_review_area)
            see(CARD_HINT)
            closeActivities()

            tapWidget(due, R.id.widget_camera)
            see("Soru çek")
        }

    // AKIS-28 yazılmaz: kamera izni bu testin dışındadır.
    @Test
    @Covers("TEK-07")
    fun deniedNotificationPermissionKeepsProcessingAndShowsWhereToAllowIt() =
        with(robot) {
            assertEquals(
                PackageManager.PERMISSION_DENIED,
                application.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS),
            )
            val late = AiReply(AiMode.DELAYED, delayMillis = LATE_REPLY_MILLIS)
            FakeAiServer(fallback = late).use { server ->
                connect(server)
                val scenario = launchShare(FlowDevice.share(application, pages.question()))
                scenario.use {
                    tap("1 fotoğrafı işle")

                    // UiAutomator beklerken Compose saati ilerlemez, izin de istenmez.
                    waitUntil { PermissionDialog.canBeDenied() }
                    PermissionDialog.deny()

                    waitFor(hasText("Bildirim kapalı, bitince buradan bakabilirsin.", substring = true))
                    tap("Sonuçları gör")
                    see("1 soru hazır")
                    assertFalse(hasNotification(readyTitle()))
                    tapDescription("Geri")
                    openReminderSettingsFromHome()
                }
            }
        }

    // AKIS-30 yazılmaz: cihaz yeniden başlatılamaz, BOOT_COMPLETED yalnız sistem tarafından gönderilir.
    @Test
    fun scheduledReminderIsRegisteredToBeRestoredAfterBoot() =
        with(robot) {
            robot.setUp()
            ActivityScenario.launch(MainActivity::class.java).use {
                val manager = WorkManager.getInstance(application)
                waitUntil {
                    runBlocking { manager.getWorkInfosForUniqueWorkFlow(REMINDER_WORK).first() }
                        .any { info -> info.state == WorkInfo.State.ENQUEUED }
                }
                assertEquals(
                    PackageManager.PERMISSION_GRANTED,
                    application.checkSelfPermission(Manifest.permission.RECEIVE_BOOT_COMPLETED),
                )
                val boot = Intent(Intent.ACTION_BOOT_COMPLETED).setPackage(application.packageName)
                waitUntil {
                    application.packageManager
                        .queryBroadcastReceivers(boot, 0)
                        .any { it.activityInfo.name.endsWith("RescheduleReceiver") }
                }
            }
        }

    private fun FlowRobot.openReminderSettingsFromHome() {
        intending(hasAction(Settings.ACTION_APP_NOTIFICATION_SETTINGS))
            .respondWith(Instrumentation.ActivityResult(Activity.RESULT_CANCELED, null))
        tapDescription("Ayarlar")
        tap(hasText("Tekrar hedefi", substring = true) and hasClickAction())
        see("Bildirim izni kapalı olduğu için hatırlatma gelemez.")
        tap("Ayarları aç")
        intended(
            allOf(
                hasAction(Settings.ACTION_APP_NOTIFICATION_SETTINGS),
                hasExtra(Settings.EXTRA_APP_PACKAGE, application.packageName),
            ),
        )
    }

    private fun FlowRobot.readyTitle() = application.resources.getQuantityString(R.plurals.result_ready, 1, 1)

    private fun tapNotification(title: String) {
        NotificationShade.open()
        NotificationShade.tap(title)
    }

    /** Geçmiş tarihli kayıt yazmak için kaydırılabilir saatli ayrı kap kullanılır; ayarlara dokunmaz. */
    private fun FlowRobot.seedDueQuestions(): Int {
        val clock = ShiftedClock()
        val seeder = SampleSeeder(DataContainer.create(application, clock), clock)
        runBlocking { seeder.seed(SampleNotebook(clock).entries) }
        val due =
            runBlocking {
                application.reviewGateway
                    .progress(LocalDate.now(clock))
                    .first()
                    .dueCount
            }
        assertTrue("Tekrar bekleyen örnek soru yok", due > 0)
        return due
    }

    /** Widget'ın gerçek görünümü kurulup dokunulur; başlatıcıya widget eklenemez. */
    private fun FlowRobot.tapWidget(
        due: Int,
        viewId: Int,
    ) {
        InstrumentationRegistry.getInstrumentation().runOnMainSync {
            val views = widgetViews(application, WidgetState.Pending(due, GOAL, 0), WidgetSize.TALL)
            val widget = views.apply(application, FrameLayout(application))
            check(widget.findViewById<View>(viewId).performClick()) { "Widget dokunuşu işlenmedi" }
        }
    }
}
