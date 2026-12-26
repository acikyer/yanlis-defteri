package com.yanlisdefteri.app.paper.draw

import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel
import com.google.zxing.qrcode.encoder.ByteMatrix
import com.google.zxing.qrcode.encoder.Encoder
import com.yanlisdefteri.app.paper.pdf.PageCanvas
import com.yanlisdefteri.core.sheet.RectMm

private const val QUIET_MODULES = 4

/** Karekodu sessiz bölgesiyle [rect] içine vektör olarak çizer. */
internal fun PageCanvas.qrCode(
    content: String,
    rect: RectMm,
) {
    val matrix: ByteMatrix = Encoder.encode(content, ErrorCorrectionLevel.L).matrix
    val module = minOf(rect.width, rect.height) / (matrix.width + 2 * QUIET_MODULES)
    val left = rect.x + (rect.width - module * matrix.width) / 2
    val top = rect.y + (rect.height - module * matrix.height) / 2
    val runs = mutableListOf<RectMm>()
    for (y in 0 until matrix.height) {
        var x = 0
        while (x < matrix.width) {
            var end = x
            while (end < matrix.width && matrix.get(end, y).toInt() == 1) end++
            if (end > x) runs.add(RectMm(left + x * module, top + y * module, (end - x) * module, module))
            x = end + 1
        }
    }
    fill(runs, gray = 0f)
}
