package com.yanlisdefteri.app.ui.queue

import android.Manifest
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.provider.Settings
import androidx.activity.compose.LocalActivityResultRegistryOwner
import androidx.activity.result.ActivityResultRegistry
import androidx.activity.result.ActivityResultRegistryOwner
import androidx.activity.result.contract.ActivityResultContract
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalContext
import androidx.core.app.ActivityOptionsCompat
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.yanlisdefteri.app.capture.PhotoQueue
import com.yanlisdefteri.app.capture.QueueStatus
import com.yanlisdefteri.app.testing.Covers
import com.yanlisdefteri.app.testing.testOutbox
import com.yanlisdefteri.app.testing.FakeConnectivity
import com.yanlisdefteri.app.testing.FakeNotificationPermission
import com.yanlisdefteri.app.testing.FakeQueue
import com.yanlisdefteri.app.testing.captureScreen
import com.yanlisdefteri.app.testing.drawnPhoto
import com.yanlisdefteri.app.testing.queueItem
import com.yanlisdefteri.app.ui.theme.YanlisDefteriTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class QueuePermissionAndCaptureTest {
    @get:Rule
    val compose = createComposeRule()

    private val connectivity = FakeConnectivity()
    private val permission = FakeNotificationPermission()
    private val launched = mutableListOf<Any?>()
    private val events = mutableListOf<String>()
    private val started = mutableListOf<Intent>()

    private val registry =
        object : ActivityResultRegistryOwner {
            override val activityResultRegistry =
                object : ActivityResultRegistry() {
                    override fun <I, O> onLaunch(
                        requestCode: Int,
                        contract: ActivityResultContract<I, O>,
                        input: I,
                        options: ActivityOptionsCompat?,
                    ) {
                        launched += input
                        dispatchResult(requestCode, false)
                    }
                }
        }

    private fun show(queue: PhotoQueue) {
        val viewModel = QueueViewModel(queue, connectivity, permission, testOutbox())
        compose.setContent {
            val base = LocalContext.current
            // Ayar ekranı gerçekten açılmadan giden istek okunur.
            val context =
                object : ContextWrapper(base) {
                    override fun startActivity(intent: Intent) {
                        started += intent
                    }
                }
            CompositionLocalProvider(
                LocalActivityResultRegistryOwner provides registry,
                LocalContext provides context,
            ) {
                YanlisDefteriTheme {
                    QueueScreen(
                        viewModel = viewModel,
                        onBack = { events += "geri" },
                        onAddPhotos = { events += "ekle" },
                        onOpenResults = { events += "sonuç" },
                        onOpenOffline = { events += "çevrimdışı" },
                    )
                }
            }
        }
    }

    private fun queue(vararg statuses: QueueStatus) =
        FakeQueue(statuses.mapIndexed { index, status -> queueItem("${index + 1}", status) })

    @Test
    fun asksForNotificationsOnceWhilePhotosAreProcessing() {
        permission.askable = true
        permission.enabled = false
        val queue = queue(QueueStatus.PROCESSING)
        show(queue)
        compose.waitForIdle()
        queue.items.value = listOf(queueItem("1", QueueStatus.PROCESSING), queueItem("2", QueueStatus.QUEUED))
        compose.waitForIdle()

        assertEquals(listOf<Any?>(Manifest.permission.POST_NOTIFICATIONS), launched)
        assertEquals(1, permission.requests)
        compose.onNodeWithText("Bildirim kapalı", substring = true).assertIsDisplayed()
    }

    @Test
    @Covers("ISL-07")
    fun closedNotificationsAreOpenedFromTheQueueInTheAppsNotificationSettings() {
        permission.enabled = false
        show(queue(QueueStatus.PROCESSING))

        compose.onNodeWithText("Ayarları aç").performClick()

        val intent = started.single()
        assertEquals(Settings.ACTION_APP_NOTIFICATION_SETTINGS, intent.action)
        assertEquals(
            ApplicationProvider.getApplicationContext<Context>().packageName,
            intent.getStringExtra(Settings.EXTRA_APP_PACKAGE),
        )
    }

    @Test
    fun settingsButtonIsAbsentWhileNotificationsAreOpenOrNothingIsProcessing() {
        val queue = queue(QueueStatus.PROCESSING)
        show(queue)
        compose.onNodeWithText("Ayarları aç").assertDoesNotExist()

        permission.enabled = false
        queue.items.value = listOf(queueItem("1", QueueStatus.READY))

        compose.onNodeWithText("Ayarları aç").assertDoesNotExist()
    }

    @Test
    fun doesNotAskWhenNothingIsProcessing() {
        permission.askable = true
        show(queue(QueueStatus.READY))
        compose.waitForIdle()

        assertEquals(emptyList<Any?>(), launched)
    }

    @Test
    fun capturesWorkingQueue() {
        val statuses =
            listOf(
                QueueStatus.READY,
                QueueStatus.READY,
                QueueStatus.RETAKE,
                QueueStatus.FAILED,
                QueueStatus.PROCESSING,
                QueueStatus.QUEUED,
            )
        val items = statuses.mapIndexed { index, status -> queueItem("${index + 1}", status, drawnPhoto(index + 1)) }

        val files =
            compose.captureScreen("queue-working") {
            QueueContent(QueueUiState(loading = false, items = items), {}, {}, {}, {}, {})
        }

        assertTrue(files.all { it.length() > 0 })
    }

    @Test
    fun capturesFinishedOfflineQueue() {
        val items =
            listOf(queueItem("1", QueueStatus.READY, drawnPhoto(1)), queueItem("2", QueueStatus.LABEL_PENDING, drawnPhoto(2)))

        val files =
            compose.captureScreen("queue-done") {
            QueueContent(QueueUiState(loading = false, items = items, online = false), {}, {}, {}, {}, {})
        }

        assertTrue(files.all { it.length() > 0 })
    }

    @Test
    fun capturesEmptyQueue() {
        val files =
            compose.captureScreen("queue-empty") { QueueContent(QueueUiState(loading = false), {}, {}, {}, {}, {}) }

        assertTrue(files.all { it.length() > 0 })
    }
}
