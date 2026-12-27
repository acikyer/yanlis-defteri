package com.yanlisdefteri.app.testing.pdf

import android.graphics.Canvas
import android.graphics.Paint
import com.google.zxing.BarcodeFormat
import com.google.zxing.qrcode.QRCodeWriter

/** Testlerin okuyacağı karekodu tuvale çizer. */
fun Canvas.drawQr(
    text: String,
    left: Float,
    top: Float,
    cell: Float = 3f,
) {
    val matrix = QRCodeWriter().encode(text, BarcodeFormat.QR_CODE, 0, 0)
    val paint = Paint()
    for (x in 0 until matrix.width) {
        for (y in 0 until matrix.height) {
            if (matrix[x, y]) drawRect(left + x * cell, top + y * cell, left + (x + 1) * cell, top + (y + 1) * cell, paint)
        }
    }
}
