package com.yanlisdefteri.app.paper.pdf

import com.yanlisdefteri.app.paper.A4_HEIGHT_MM
import com.yanlisdefteri.app.paper.MmLine
import com.yanlisdefteri.app.paper.MmRect

data class Stroke(
    val widthPt: Float,
    val gray: Float,
    val dashPt: Float = 0f,
)

data class TextStyle(
    val font: PdfFont,
    val sizePt: Float,
    val gray: Float,
)

/** Bir sayfanın içerik akışı; koordinatlar milimetre ve sol üstten. */
class PageCanvas {
    private val content = StringBuilder()
    private val images = sortedSetOf<Int>()

    val imageIds: Set<Int> get() = images

    fun text(
        style: TextStyle,
        leftMm: Float,
        baselineMm: Float,
        text: String,
    ) {
        if (text.isEmpty()) return
        content.append("BT /${style.font.resourceName} ${pdfNumber(style.sizePt)} Tf ${pdfNumber(style.gray)} g ")
        content.append("${x(leftMm)} ${y(baselineMm)} Td ${style.font.encode(text)} Tj ET\n")
    }

    fun line(
        line: MmLine,
        stroke: Stroke,
    ) {
        val dash = if (stroke.dashPt > 0f) "[${pdfNumber(stroke.dashPt)}] 0 d " else ""
        content.append("q ${pdfNumber(stroke.widthPt)} w ${pdfNumber(stroke.gray)} G $dash")
        content.append("${x(line.x1)} ${y(line.y1)} m ${x(line.x2)} ${y(line.y2)} l S Q\n")
    }

    /** Aynı renkteki dikdörtgenler tek yol olarak doldurulur; aralarında dikiş izi kalmaz. */
    fun fill(
        rects: List<MmRect>,
        gray: Float,
    ) {
        content.append("q ${pdfNumber(gray)} g\n")
        rects.forEach { rect ->
            content.append("${x(rect.left)} ${y(rect.bottom)} ${x(rect.width)} ${x(rect.height)} re\n")
        }
        content.append("f Q\n")
    }

    fun image(
        objectId: Int,
        rect: MmRect,
    ) {
        images.add(objectId)
        content.append("q ${x(rect.width)} 0 0 ${x(rect.height)} ${x(rect.left)} ${y(rect.bottom)} cm /Im$objectId Do Q\n")
    }

    fun bytes(): ByteArray = content.toString().toByteArray(Charsets.US_ASCII)

    private fun x(mm: Float): String = pdfNumber(mmToPt(mm))

    private fun y(mm: Float): String = pdfNumber(mmToPt(A4_HEIGHT_MM - mm))
}
