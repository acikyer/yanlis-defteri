package com.yanlisdefteri.app.testing

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.net.Uri
import androidx.test.core.app.ApplicationProvider
import com.yanlisdefteri.app.capture.CaptureOutbox
import com.yanlisdefteri.app.capture.PhotoIntake
import com.yanlisdefteri.app.capture.PhotoQueue
import com.yanlisdefteri.app.capture.QueueItem
import com.yanlisdefteri.app.capture.QueueStatus
import com.yanlisdefteri.app.capture.QueueStep
import com.yanlisdefteri.app.processing.LabelProblem
import com.yanlisdefteri.app.share.ShareIntentParser
import com.yanlisdefteri.app.share.SharedContent
import com.yanlisdefteri.app.share.SharedInbox
import com.yanlisdefteri.app.ui.queue.Connectivity
import com.yanlisdefteri.app.ui.queue.NotificationPermission
import com.yanlisdefteri.core.model.Subject
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import java.io.File
import java.time.Instant
import java.util.UUID

class FakeQueue(
    items: List<QueueItem> = emptyList(),
) : PhotoQueue {
    override val items = MutableStateFlow(items)

    /** Doluysa önceki partilerden kalanları da içeren etiket sırası yerine geçer. */
    var waiting: List<QueueItem>? = null
    override val labelProblem = MutableStateFlow<LabelProblem?>(null)
    override val labelPending: Flow<List<QueueItem>>
        get() = waiting?.let(::flowOf) ?: super.labelPending
    val retried = mutableListOf<String>()
    var retryGate: CompletableDeferred<Unit>? = null
    var retryError: Exception? = null

    override suspend fun retry(photoId: String) {
        retried += photoId
        retryGate?.await()
        retryError?.let { throw it }
    }
}

class SilentQueue : PhotoQueue {
    override val items: Flow<List<QueueItem>> = kotlinx.coroutines.flow.flow { kotlinx.coroutines.awaitCancellation() }

    override suspend fun retry(photoId: String) = Unit
}

class FakeConnectivity(
    value: Boolean = true,
) : Connectivity {
    override val online = MutableStateFlow(value)
}

class FakeNotificationPermission(
    var enabled: Boolean = true,
    var askable: Boolean = false,
) : NotificationPermission {
    var requests = 0

    override fun shouldRequest(): Boolean = askable

    override fun markRequested() {
        askable = false
        requests++
    }

    override fun isEnabled(): Boolean = enabled
}

/** Boş klasörle kurulan gerçek bekleme alanı. */
fun testOutbox(intake: PhotoIntake = FakeIntake()): CaptureOutbox {
    val context: Context = ApplicationProvider.getApplicationContext()
    val directory = File(context.cacheDir, "outbox-${UUID.randomUUID()}")
    val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    return CaptureOutbox(directory, intake, scope, Dispatchers.Main.immediate, Dispatchers.Main.immediate)
}

fun queueItem(
    id: String,
    status: QueueStatus,
    image: File? = null,
    addedAt: Instant = Instant.parse("2026-12-26T13:10:00Z"),
    questionId: String? = null,
    step: QueueStep? = null,
) = QueueItem(id, status, image, addedAt, questionId, step)

/** Kodla çizilmiş sahte soru fotoğrafı. */
fun drawnPhoto(number: Int): File {
    val context: Context = ApplicationProvider.getApplicationContext()
    val bitmap = Bitmap.createBitmap(300, 400, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bitmap)
    canvas.drawColor(Color.rgb(225, 222, 212))
    val paint = Paint().apply { color = Color.DKGRAY }
    paint.textSize = 28f
    canvas.drawText("Soru $number", 24f, 50f, paint)
    repeat(6) { canvas.drawRect(24f, 80f + it * 26, 270f - it * 14, 90f + it * 26, paint) }
    paint.color = Color.rgb(40, 90, 180)
    canvas.drawCircle(150f, 300f, 40f + number * 4, paint)
    return File(context.cacheDir, "drawn-$number.jpg").also { file ->
        file.outputStream().use { bitmap.compress(Bitmap.CompressFormat.JPEG, 90, it) }
    }
}

fun inboxWith(content: SharedContent.Images): SharedInbox {
    val inbox = SharedInbox(ShareIntentParser("com.yanlisdefteri.app") { "WhatsApp" })
    inbox.offer(content)
    return inbox
}

fun SharedInbox.offer(content: SharedContent.Images) {
    val intent =
        android.content.Intent(android.content.Intent.ACTION_SEND_MULTIPLE)
            .setType("image/jpeg")
            .putParcelableArrayListExtra(android.content.Intent.EXTRA_STREAM, ArrayList(content.uris))
    accept(intent, content.sourceName?.let { Uri.parse("android-app://com.whatsapp") })
}

fun sharedUris(count: Int): List<Uri> = List(count) { Uri.parse("content://baska.uygulama/foto/${it + 1}") }
