package com.yanlisdefteri.app.e2e

import android.app.Activity
import android.app.Notification
import android.app.NotificationManager
import android.content.Intent
import android.net.Uri
import androidx.test.core.app.ActivityScenario
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.runner.lifecycle.ActivityLifecycleMonitorRegistry
import androidx.test.runner.lifecycle.Stage
import com.yanlisdefteri.app.MainActivity
import com.yanlisdefteri.app.flow.FlowDevice
import com.yanlisdefteri.app.flow.FlowRobot
import com.yanlisdefteri.app.flow.waitUntil
import com.yanlisdefteri.app.testing.ai.FakeAiServer
import com.yanlisdefteri.data.db.PhotoSource
import kotlinx.coroutines.runBlocking
import java.io.File

internal fun FlowRobot.connect(server: FakeAiServer) =
    runBlocking {
        data.settings.setApiKey(FakeAiServer.KEY)
        data.settings.setConnection(server.baseUrl, FakeAiServer.MODEL)
    }

/** Ekran açmadan fotoğrafı işlem sırasına koyar. */
internal fun FlowRobot.enqueue(file: File) =
    runBlocking {
        val uri = FlowDevice.share(application, file)
        val summary =
            application.container.processing.importService
                .importImages(listOf(uri), null, PhotoSource.GALLERY)
        check(summary.photoIds.size == 1) { "Fotoğraf sıraya alınamadı" }
    }

/** Başka uygulamadan paylaşılmış gibi açar. */
internal fun FlowRobot.launchShare(uri: Uri): ActivityScenario<MainActivity> =
    ActivityScenario.launch(
        Intent(application, MainActivity::class.java)
            .setAction(Intent.ACTION_SEND)
            .setType("image/jpeg")
            .putExtra(Intent.EXTRA_STREAM, uri),
    )

internal fun FlowRobot.hasNotification(title: String): Boolean =
    application
        .getSystemService(NotificationManager::class.java)
        .activeNotifications
        .any {
            it.notification.extras
                .getCharSequence(Notification.EXTRA_TITLE)
                ?.toString() == title
        }

internal fun FlowRobot.awaitNotification(title: String) = waitUntil { hasNotification(title) }

private fun openActivities(): List<Activity> {
    val monitor = ActivityLifecycleMonitorRegistry.getInstance()
    return Stage.entries.filter { it != Stage.DESTROYED }.flatMap { monitor.getActivitiesInStage(it) }
}

/** Bildirimden ve widget'tan açılanlar dahil bütün ekranları kapatır. */
internal fun FlowRobot.closeActivities() {
    val instrumentation = InstrumentationRegistry.getInstrumentation()
    instrumentation.runOnMainSync { openActivities().forEach { it.finish() } }
    waitUntil {
        var open = true
        instrumentation.runOnMainSync { open = openActivities().isNotEmpty() }
        !open
    }
}
