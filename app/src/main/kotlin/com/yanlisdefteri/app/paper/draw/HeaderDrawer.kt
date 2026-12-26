package com.yanlisdefteri.app.paper.draw

import com.yanlisdefteri.app.paper.MmLine
import com.yanlisdefteri.app.paper.MmRect
import com.yanlisdefteri.app.paper.PaperRequest
import com.yanlisdefteri.app.paper.pdf.PageCanvas
import com.yanlisdefteri.app.paper.pdf.PdfDocument
import com.yanlisdefteri.app.paper.pdf.TextStyle
import com.yanlisdefteri.app.paper.pdf.mmToPt
import com.yanlisdefteri.app.paper.pdf.ptToMm
import java.time.format.DateTimeFormatter

private const val TITLE_PT = 15f
private const val TITLE_MIN_PT = 10f
private const val TITLE_HEIGHT_SHARE = 0.6f
private const val META_PT = 9f
private const val META_HEIGHT_SHARE = 0.4f
private const val NAME_LABEL = "Ad soyad:"
private const val NAME_LINE_MM = 40f
private const val GAP_MM = 5f
private const val LABEL_GAP_MM = 1.5f
private const val RULE_CLEARANCE_SHARE = 0.25f
private const val MAX_CLEARANCE_MM = 3f
private const val LOGO_MAX_WIDTH_MM = 35f

internal val PAPER_DATE: DateTimeFormatter = DateTimeFormatter.ofPattern("dd.MM.yyyy")

/** Bir kez gömülüp her başlıkta yinelenen logo. */
data class Logo(
    val objectId: Int,
    val widthPx: Int,
    val heightPx: Int,
)

/** Soldan logo ve başlık, sağdan ad soyad ve tarih; altında 1,5 pt çizgi. */
internal class HeaderDrawer(
    private val document: PdfDocument,
    private val request: PaperRequest,
    private val logo: Logo?,
) {
    fun draw(
        canvas: PageCanvas,
        rect: MmRect,
    ) {
        val ruleY = rect.bottom - ptToMm(HEADER_RULE.widthPt) / 2
        canvas.line(MmLine(rect.left, ruleY, rect.right, ruleY), HEADER_RULE)
        val baseline = rect.bottom - minOf(MAX_CLEARANCE_MM, rect.height * RULE_CLEARANCE_SHARE)
        val left = drawLogo(canvas, rect, baseline)
        val right = drawMeta(canvas, rect, left, baseline)
        drawTitle(canvas, rect, left, right - left, baseline)
    }

    private fun drawLogo(
        canvas: PageCanvas,
        rect: MmRect,
        baseline: Float,
    ): Float {
        if (logo == null) return rect.left
        val scale = minOf(LOGO_MAX_WIDTH_MM / logo.widthPx, (baseline - rect.top) / logo.heightPx)
        val width = logo.widthPx * scale
        val height = logo.heightPx * scale
        canvas.image(logo.objectId, MmRect(rect.left, baseline - height, width, height))
        return rect.left + width + LABEL_GAP_MM * 2
    }

    /** Sağ bloğu çizer ve başlığın bitmesi gereken yeri döner. */
    private fun drawMeta(
        canvas: PageCanvas,
        rect: MmRect,
        left: Float,
        baseline: Float,
    ): Float {
        val font = document.regular
        val size = minOf(META_PT, mmToPt(rect.height * META_HEIGHT_SHARE))
        var edge = rect.right
        if (request.settings.showDate) {
            val date = PAPER_DATE.format(request.date)
            edge -= font.widthMm(date, size)
            canvas.text(TextStyle(font, size, INK), edge, baseline, date)
            edge -= GAP_MM
        }
        if (request.settings.showName) {
            val label = font.widthMm(NAME_LABEL, size) + LABEL_GAP_MM
            val line = minOf(NAME_LINE_MM, (edge - left) / 2 - label).coerceAtLeast(0f)
            edge -= label + line
            canvas.text(TextStyle(font, size, MUTED), edge, baseline, NAME_LABEL)
            canvas.line(MmLine(edge + label, baseline, edge + label + line, baseline), NAME_LINE)
            edge -= GAP_MM
        }
        return edge
    }

    private fun drawTitle(
        canvas: PageCanvas,
        rect: MmRect,
        left: Float,
        width: Float,
        baseline: Float,
    ) {
        val font = document.bold
        val start = minOf(TITLE_PT, mmToPt(rect.height * TITLE_HEIGHT_SHARE))
        val size = fitSize(request.title, font, start, TITLE_MIN_PT, width)
        canvas.text(TextStyle(font, size, INK), left, baseline, ellipsize(request.title, font, size, width))
    }
}
