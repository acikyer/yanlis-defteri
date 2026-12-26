package com.yanlisdefteri.app.paper.draw

import com.yanlisdefteri.app.paper.MmLine
import com.yanlisdefteri.app.paper.pdf.PageCanvas
import com.yanlisdefteri.app.paper.pdf.PdfFont
import com.yanlisdefteri.app.paper.pdf.Stroke

internal const val INK = 0.1f
internal const val MUTED = 0.45f

internal val HEADER_RULE = Stroke(widthPt = 1.5f, gray = INK)
internal val SEPARATOR = Stroke(widthPt = 0.5f, gray = 0.75f)
internal val CUT_LINE = Stroke(widthPt = 0.7f, gray = 0.5f, dashPt = 3f)
internal val SOLUTION_LINE = Stroke(widthPt = 0.5f, gray = 0.78f)
internal val NAME_LINE = Stroke(widthPt = 0.6f, gray = MUTED)

private const val ELLIPSIS = "…"

internal fun PageCanvas.lines(
    lines: List<MmLine>,
    stroke: Stroke,
) = lines.forEach { line(it, stroke) }

/** Sığmayan metni sondan kısaltıp üç nokta koyar; hiç sığmıyorsa boş döner. */
internal fun ellipsize(
    text: String,
    font: PdfFont,
    sizePt: Float,
    widthMm: Float,
): String {
    if (font.widthMm(text, sizePt) <= widthMm) return text
    return generateSequence(text.length) { end -> if (end > 0) text.offsetByCodePoints(end, -1) else null }
        .drop(1)
        .map { text.substring(0, it).trimEnd() + ELLIPSIS }
        .firstOrNull { font.widthMm(it, sizePt) <= widthMm }
        .orEmpty()
}

/** Önce yazıyı küçültür, [minSizePt] de yetmezse keser. */
internal fun fitSize(
    text: String,
    font: PdfFont,
    sizePt: Float,
    minSizePt: Float,
    widthMm: Float,
): Float {
    val width = font.widthMm(text, sizePt)
    if (width <= widthMm || width <= 0f) return sizePt
    return (sizePt * widthMm / width).coerceAtLeast(minOf(minSizePt, sizePt))
}
