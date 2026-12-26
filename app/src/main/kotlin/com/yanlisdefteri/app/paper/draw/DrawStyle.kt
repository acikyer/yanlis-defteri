package com.yanlisdefteri.app.paper.draw

import com.yanlisdefteri.app.paper.pdf.PdfFont
import com.yanlisdefteri.app.paper.pdf.Stroke

internal const val INK = 0.1f
internal const val MUTED = 0.45f

internal val HEADER_RULE = Stroke(widthPt = 1.5f, gray = INK)
internal val CUT_LINE = Stroke(widthPt = 0.7f, gray = 0.5f, dashPt = 3f)
internal val SOLUTION_LINE = Stroke(widthPt = 0.5f, gray = 0.82f)
internal val SEPARATOR = Stroke(widthPt = 0.75f, gray = 0.72f)

private const val ELLIPSIS = "…"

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

private const val PART = ", "
private const val QUESTION_PREFIX = "soru "

/** "Kitap, test, soru N" sığmazsa önce kitap adı kısalır; soruyu bulduran test ve numara kalır. */
internal fun ellipsizeSource(
    text: String,
    font: PdfFont,
    sizePt: Float,
    widthMm: Float,
): String {
    val parts = text.split(PART)
    val kept = if (parts.size > 2 && parts.last().startsWith(QUESTION_PREFIX)) 2 else 1
    if (font.widthMm(text, sizePt) <= widthMm || parts.size <= kept) return ellipsize(text, font, sizePt, widthMm)
    val tail = PART + parts.takeLast(kept).joinToString(PART)
    val head = ellipsize(parts.dropLast(kept).joinToString(PART), font, sizePt, widthMm - font.widthMm(tail, sizePt))
    return if (head.isEmpty()) ellipsize(tail.removePrefix(PART), font, sizePt, widthMm) else head + tail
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
