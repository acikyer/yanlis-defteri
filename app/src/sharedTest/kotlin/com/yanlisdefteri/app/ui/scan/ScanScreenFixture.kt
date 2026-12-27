package com.yanlisdefteri.app.ui.scan

import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.Paint
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.test.platform.app.InstrumentationRegistry
import com.yanlisdefteri.app.scan.FramePoint
import com.yanlisdefteri.app.scan.ScanState
import com.yanlisdefteri.app.scan.ScannedQuestion
import java.io.File
import java.time.LocalDate
import androidx.compose.ui.graphics.Color as ComposeColor

internal val markerCorners =
    listOf(FramePoint(0.6f, 0.28f), FramePoint(0.84f, 0.3f), FramePoint(0.82f, 0.45f), FramePoint(0.58f, 0.43f))

/** Kamera yerine geçen yapay kâğıt. */
@Composable
internal fun FakeCamera(modifier: Modifier = Modifier) {
    Canvas(modifier) {
        drawRect(ComposeColor(0xFF6F7687))
        rotate(5f) {
            drawRect(ComposeColor(0xFFECEDF2), Offset(size.width * 0.08f, 0f), Size(size.width * 0.86f, size.height * 0.62f))
        }
        val cell = Size(size.width * 0.22f / 6, size.height * 0.15f / 6)
        for (index in 0 until 36) {
            if ((index * 7 + index / 6) % 3 != 1) {
                val corner = Offset(size.width * 0.6f + cell.width * (index % 6), size.height * 0.29f + cell.height * (index / 6))
                drawRect(ComposeColor.Black, corner, cell)
            }
        }
    }
}

internal fun sampleQuestion(): ScannedQuestion {
    val image = File(InstrumentationRegistry.getInstrumentation().targetContext.cacheDir, "scan-sample.png")
    val bitmap = Bitmap.createBitmap(350, 400, Bitmap.Config.ARGB_8888)
    val canvas = android.graphics.Canvas(bitmap)
    canvas.drawColor(Color.WHITE)
    val paint = Paint().apply { color = Color.DKGRAY }
    for (line in 0 until 5) canvas.drawRect(30f, 40f + line * 40, 320f - line * 20, 52f + line * 40, paint)
    paint.color = Color.BLUE
    canvas.drawCircle(175f, 300f, 60f, paint)
    image.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
    return ScannedQuestion("7", "Olasılık", "Matematik soru bankası", LocalDate.of(2026, 12, 25), image)
}

/** Ekrandan dönen olayların kaydı. */
internal class RecordedActions {
    val events = mutableListOf<String>()
    val actions =
        ScanActions(
            onClose = { events += "close" },
            onToggleTorch = { events += "torch" },
            onAnswer = { events += "answer $it" },
            onDismiss = { events += "dismiss" },
            onOpenQuestion = { events += "open $it" },
            onRequestPermission = { events += "permission" },
            onOpenSettings = { events += "settings" },
            onRetryCamera = { events += "retry" },
        )
}

@Composable
internal fun TestScanScreen(
    state: ScanState,
    camera: CameraStatus = CameraStatus.READY,
    torchOn: Boolean? = false,
    actions: ScanActions = RecordedActions().actions,
) {
    ScanScreen(
        camera = camera,
        state = state,
        markers = markerCorners.takeIf { state is ScanState.Found },
        torchOn = torchOn,
        actions = actions,
        preview = { FakeCamera(it) },
    )
}
