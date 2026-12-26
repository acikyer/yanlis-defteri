package com.yanlisdefteri.app.ui.camera

import android.graphics.Bitmap
import android.net.Uri
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.lifecycle.SavedStateHandle
import androidx.test.core.app.ApplicationProvider
import com.yanlisdefteri.app.camera.FrameHint
import com.yanlisdefteri.app.camera.FramePoint
import com.yanlisdefteri.app.camera.FrameReport
import com.yanlisdefteri.app.capture.IntakeSummary
import com.yanlisdefteri.app.capture.PhotoIntake
import com.yanlisdefteri.app.ui.navigation.CameraRoute
import com.yanlisdefteri.core.model.Subject
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import java.io.File
import java.util.concurrent.CopyOnWriteArrayList

class FakeIntake : PhotoIntake {
    data class Call(
        val file: File,
        val replacesPhotoId: Long?,
        val bytes: String,
    )

    val calls = CopyOnWriteArrayList<Call>()
    var failure: Exception? = null
    var unreadable = false

    /** Doluysa ekleme bu tamamlanana kadar bekler. */
    var gate: CompletableDeferred<Unit>? = null

    override suspend fun add(
        images: List<Uri>,
        subject: Subject?,
        replacesPhotoId: Long?,
    ): IntakeSummary {
        val file = File(requireNotNull(images.single().path))
        calls.add(Call(file, replacesPhotoId, file.readText()))
        gate?.await()
        failure?.let { throw it }
        if (unreadable) return IntakeSummary(emptyList(), 1)
        return IntakeSummary(listOf(calls.size.toLong()), 0)
    }
}

class FakeCamera(
    private val status: CameraStatus = CameraStatus.Ready(hasFlash = true),
) : CameraDevice {
    var torch = false
    var shots = 0

    /** Doluysa sonuç [finishShot] çağrılana kadar verilmez. */
    var holdShots = false
    var failShots = false
    var frameSink: (FrameReport) -> Unit = {}
    private var pending: (() -> Unit)? = null

    @Composable
    override fun Preview(
        torchOn: Boolean,
        onStatus: (CameraStatus) -> Unit,
        onFrame: (FrameReport) -> Unit,
        modifier: Modifier,
    ) {
        torch = torchOn
        frameSink = onFrame
        LaunchedEffect(Unit) { onStatus(status) }
        FakePage(modifier)
    }

    override fun takePhoto(
        target: File,
        onResult: (saved: Boolean) -> Unit,
    ) {
        shots++
        val number = shots
        val deliver = {
            if (!failShots) target.writeText("foto-$number")
            onResult(!failShots)
        }
        if (holdShots) pending = deliver else deliver()
    }

    fun finishShot() {
        pending?.invoke()
        pending = null
    }
}

@Composable
fun FakePage(modifier: Modifier = Modifier) {
    Canvas(modifier.fillMaxSize()) {
        drawRect(Color(0xFFE4E1DA))
        repeat(9) { line ->
            drawRect(
                Color(0xFF33333B),
                topLeft = Offset(size.width * 0.14f, size.height * (0.34f + line * 0.042f)),
                size = Size(size.width * (if (line % 3 == 2) 0.5f else 0.72f), size.height * 0.012f),
            )
        }
    }
}

fun sampleThumbnail(): ImageBitmap {
    val bitmap = Bitmap.createBitmap(96, 116, Bitmap.Config.ARGB_8888)
    bitmap.eraseColor(android.graphics.Color.WHITE)
    for (y in 20 until 90 step 12) {
        for (x in 12 until 84) bitmap.setPixel(x, y, android.graphics.Color.DKGRAY)
    }
    return bitmap.asImageBitmap()
}

val sampleReport =
    FrameReport(
        hint = FrameHint.SMALL_TEXT,
        corners =
            listOf(FramePoint(92f, 205f), FramePoint(390f, 190f), FramePoint(400f, 470f), FramePoint(102f, 485f)),
        width = 480,
        height = 640,
    )

fun cameraViewModel(
    intake: PhotoIntake,
    route: CameraRoute = CameraRoute(),
    savedState: SavedStateHandle = SavedStateHandle(),
    directory: File = File(ApplicationProvider.getApplicationContext<android.content.Context>().cacheDir, "capture"),
) = CameraViewModel(
    savedState = savedState,
    route = route,
    intake = intake,
    appScope = CoroutineScope(SupervisorJob() + Dispatchers.Main),
    captureDir = directory,
    loadThumbnail = { null },
    ioDispatcher = Dispatchers.Main,
)
