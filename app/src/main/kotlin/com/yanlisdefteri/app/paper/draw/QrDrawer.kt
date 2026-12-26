package com.yanlisdefteri.app.paper.draw

import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel
import com.google.zxing.qrcode.encoder.ByteMatrix
import com.google.zxing.qrcode.encoder.Encoder
import com.yanlisdefteri.app.paper.MmRect
import com.yanlisdefteri.app.paper.pdf.PageCanvas

private const val QUIET_MODULES = 4

/** Karekodu sessiz bölgesiyle [rect] içine vektör olarak çizer. */
internal fun PageCanvas.qrCode(
    content: String,
    rect: MmRect,
) {
    val matrix: ByteMatrix = Encoder.encode(content, ErrorCorrectionLevel.M).matrix
    val module = minOf(rect.width, rect.height) / (matrix.width + 2 * QUIET_MODULES)
    val left = rect.left + (rect.width - module * matrix.width) / 2
    val top = rect.top + (rect.height - module * matrix.height) / 2
    val runs = mutableListOf<MmRect>()
    for (y in 0 until matrix.height) {
        var x = 0
        while (x < matrix.width) {
            var end = x
            while (end < matrix.width && matrix.get(end, y).toInt() == 1) end++
            if (end > x) runs.add(MmRect(left + x * module, top + y * module, (end - x) * module, module))
            x = end + 1
        }
    }
    fill(runs, gray = 0f)
}
