package com.yanlisdefteri.app.ui.navigation

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.ImageBitmap
import com.yanlisdefteri.app.capture.CaptureOutbox
import com.yanlisdefteri.app.capture.PhotoIntake
import com.yanlisdefteri.app.capture.PhotoQueue
import com.yanlisdefteri.app.gallery.MediaGallery
import com.yanlisdefteri.app.gallery.MediaStoreGallery
import com.yanlisdefteri.app.gallery.PhotoSharpnessCheck
import com.yanlisdefteri.app.gallery.SharpnessCheck
import com.yanlisdefteri.app.pdf.PdfPageExporter
import com.yanlisdefteri.app.pdf.PdfReader
import com.yanlisdefteri.app.pdf.RendererPdfReader
import com.yanlisdefteri.app.share.ShareIntentParser
import com.yanlisdefteri.app.share.SharedInbox
import com.yanlisdefteri.app.ui.camera.CameraDevice
import com.yanlisdefteri.app.ui.camera.CameraPermission
import com.yanlisdefteri.app.ui.camera.captureThumbnailLoader
import com.yanlisdefteri.app.ui.camera.rememberCameraPermission
import com.yanlisdefteri.app.ui.camera.rememberCameraXDevice
import com.yanlisdefteri.app.ui.queue.AndroidConnectivity
import com.yanlisdefteri.app.ui.queue.AndroidNotificationPermission
import com.yanlisdefteri.app.ui.queue.Connectivity
import com.yanlisdefteri.app.ui.queue.NotificationPermission
import kotlinx.coroutines.CoroutineScope
import java.io.File
import java.time.Clock

/** Soru ekleme ekranlarının bağımlılıkları; uygulama ömrü boyunca tek örnek kurulur. */
@Suppress("LongParameterList") // Ekleme ekranlarının tek kurulum noktası; testler her birini ayrı sahteyle verir.
class CaptureDependencies(
    val intake: PhotoIntake,
    val queue: PhotoQueue,
    val inbox: SharedInbox,
    val connectivity: Connectivity,
    val notifications: NotificationPermission,
    val gallery: MediaGallery,
    val sharpness: SharpnessCheck,
    val pdfReader: PdfReader,
    val pdfExporter: PdfPageExporter,
    val outbox: CaptureOutbox,
    val singleShotDir: File,
    val loadThumbnail: suspend (File) -> ImageBitmap?,
    val appScope: CoroutineScope,
    val clock: Clock,
    val cameraDevice: @Composable () -> CameraDevice = { rememberCameraXDevice() },
    val cameraPermission: @Composable () -> CameraPermission = { rememberCameraPermission() },
)

fun captureDependencies(
    context: Context,
    intake: PhotoIntake,
    queue: PhotoQueue,
    appScope: CoroutineScope,
): CaptureDependencies {
    val appContext = context.applicationContext
    val outbox = CaptureOutbox(File(appContext.filesDir, "capture/queue"), intake, appScope)
    outbox.resume()
    return CaptureDependencies(
        intake = intake,
        queue = queue,
        inbox = SharedInbox(ShareIntentParser.from(appContext)),
        connectivity = AndroidConnectivity(appContext),
        notifications = AndroidNotificationPermission(appContext),
        gallery = MediaStoreGallery(appContext),
        sharpness = PhotoSharpnessCheck(appContext),
        pdfReader = RendererPdfReader(appContext),
        pdfExporter = PdfPageExporter(appContext.cacheDir),
        outbox = outbox,
        singleShotDir = File(appContext.cacheDir, "capture/single"),
        loadThumbnail = captureThumbnailLoader(appContext),
        appScope = appScope,
        clock = Clock.systemDefaultZone(),
    )
}
