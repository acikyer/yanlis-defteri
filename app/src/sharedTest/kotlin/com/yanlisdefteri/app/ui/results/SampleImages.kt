package com.yanlisdefteri.app.ui.results

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import androidx.test.platform.app.InstrumentationRegistry
import java.io.File

/** Gerçek sayfa yerine kodla çizilen örnek soru görseli. */
fun sampleImage(
    name: String,
    lines: List<String>,
): String {
    val bitmap = Bitmap.createBitmap(480, 552, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bitmap)
    canvas.drawColor(Color.WHITE)
    val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { textSize = 34f }
    paint.color = Color.BLACK
    lines.forEachIndexed { index, line -> canvas.drawText(line, 24f, 60f + index * 56f, paint) }
    val file = File(InstrumentationRegistry.getInstrumentation().targetContext.cacheDir, "$name.png")
    file.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
    return file.absolutePath
}
