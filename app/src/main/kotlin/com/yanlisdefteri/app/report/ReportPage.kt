// Sayılar punto cinsinden sayfa yerleşimidir; ad vermek okunurluk katmaz.
@file:Suppress("MagicNumber")

package com.yanlisdefteri.app.report

import android.content.Context
import android.graphics.Canvas
import android.graphics.RectF
import androidx.compose.ui.graphics.Color
import com.yanlisdefteri.app.R
import com.yanlisdefteri.app.ui.theme.LightAppColors

internal const val MARGIN = 48f
internal const val CONTENT_WIDTH = PAGE_WIDTH - 2 * MARGIN
private const val FOOTER_TOP = PAGE_HEIGHT - 56f
private const val GRID_CELL = 18f
private const val GRID_ALPHA = 33
private const val PREVIOUS_BAR_ALPHA = 115
private const val BAR_LABEL_WIDTH = 100f
private const val BAR_MAX = 320f
private const val BAR_HEIGHT = 18f
private const val BAR_MIN = 4f

private data class BarRow(
    val label: String,
    val value: Int,
    val max: Int,
    val strong: Boolean,
)

/** Baskı için her zaman açık renklerle çizer. */
internal class ReportPage(
    context: Context,
    private val report: WeeklyReport,
    private val weeksAgo: Int,
) {
    private val resources = context.resources
    private val colors = LightAppColors
    private val style = PdfStyle(context)
    private val range = weekRange(report.weekStart, report.weekEnd)

    fun draw(canvas: Canvas) {
        var y = header(canvas)
        y = summary(canvas, y + 18f)
        y = comparison(canvas, y + 28f, R.string.report_new_mistakes, colors.dangerFill) { it.newMistakes }
        y = comparison(canvas, y + 18f, R.string.report_solved_in_review, colors.successFill) { it.solvedInReview }
        PdfTopics(style, resources, report.weakTopics).draw(canvas, y + 26f, FOOTER_TOP - 8f)
        footer(canvas)
    }

    private fun header(canvas: Canvas): Float {
        val brand = style.text(11f, style.semibold, colors.accent)
        canvas.drawText(resources.getString(R.string.app_name), MARGIN, 58f, brand)
        val title = style.text(26f, style.bold, colors.ink)
        canvas.drawText(resources.getString(R.string.report_title), MARGIN, 90f, title)
        canvas.drawText(range, MARGIN, 110f, style.text(12f, style.regular, colors.muted))
        return 112f
    }

    private fun summary(
        canvas: Canvas,
        top: Float,
    ): Float {
        val paint = style.text(20f, style.bold, colors.onHero)
        val sentence = style.layout(summarySentence(resources, report, weeksAgo), paint, CONTENT_WIDTH - 40f)
        val card = RectF(MARGIN, top, MARGIN + CONTENT_WIDTH, top + sentence.height + 36f)
        canvas.drawRoundRect(card, 14f, 14f, style.fill(colors.hero))
        grid(canvas, card)
        style.draw(canvas, sentence, MARGIN + 20f, top + 18f)
        return card.bottom
    }

    private fun grid(
        canvas: Canvas,
        card: RectF,
    ) {
        val line = style.fill(colors.onHero).apply { alpha = GRID_ALPHA }
        var x = card.left + GRID_CELL
        while (x < card.right) {
            canvas.drawRect(x, card.top, x + 1f, card.bottom, line)
            x += GRID_CELL
        }
        var y = card.top + GRID_CELL
        while (y < card.bottom) {
            canvas.drawRect(card.left, y, card.right, y + 1f, line)
            y += GRID_CELL
        }
    }

    private fun comparison(
        canvas: Canvas,
        top: Float,
        title: Int,
        color: Color,
        value: (WeekCounts) -> Int,
    ): Float {
        canvas.drawText(resources.getString(title), MARGIN, top + 12f, style.text(13f, style.semibold, colors.ink))
        val current = value(WeekCounts(report.newMistakes, report.solvedInReview))
        val previous = report.previous?.let(value)
        val max = maxOf(current, previous ?: 0, 1)
        val (currentLabel, previousLabel) = comparisonLabels(resources, weeksAgo)
        var y = top + 22f
        bar(canvas, y, BarRow(currentLabel, current, max, strong = true), color)
        y += BAR_HEIGHT + 6f
        if (previous != null) {
            bar(canvas, y, BarRow(previousLabel, previous, max, strong = false), colors.checkBorder)
            y += BAR_HEIGHT + 6f
        }
        return y
    }

    private fun bar(
        canvas: Canvas,
        top: Float,
        row: BarRow,
        color: Color,
    ) {
        val baseline = top + 13f
        val labelColor = if (row.strong) colors.ink else colors.muted
        canvas.drawText(row.label, MARGIN, baseline, style.text(11f, style.regular, labelColor))
        val left = MARGIN + BAR_LABEL_WIDTH
        val width = if (row.value <= 0) 0f else (BAR_MAX * row.value / row.max).coerceAtLeast(BAR_MIN)
        if (width > 0f) {
            val paint = style.fill(color)
            if (!row.strong) paint.alpha = PREVIOUS_BAR_ALPHA
            canvas.drawRoundRect(RectF(left, top, left + width, top + BAR_HEIGHT), 4f, 4f, paint)
        }
        val face = if (row.strong) style.bold else style.medium
        val number = style.text(if (row.strong) 14f else 12f, face, colors.ink)
        canvas.drawText(row.value.toString(), left + width + if (width > 0f) 8f else 0f, baseline + 1f, number)
    }

    private fun footer(canvas: Canvas) {
        canvas.drawRect(MARGIN, FOOTER_TOP, MARGIN + CONTENT_WIDTH, FOOTER_TOP + 0.75f, style.fill(colors.line))
        val footer = "${resources.getString(R.string.app_name)} · $range"
        canvas.drawText(footer, MARGIN, FOOTER_TOP + 18f, style.text(9f, style.regular, colors.muted))
    }
}
