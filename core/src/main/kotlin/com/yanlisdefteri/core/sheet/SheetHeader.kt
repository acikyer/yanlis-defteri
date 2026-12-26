package com.yanlisdefteri.core.sheet

import java.time.format.DateTimeFormatter
import com.yanlisdefteri.core.sheet.SheetMetrics as M

private const val LOGO = 9.0
private const val SPACE = 4.0
private const val DATE_WIDTH = 19.0
private const val NAME_WIDTH = 58.0
private const val ROW_TOP = 1.0
private const val ROW_HEIGHT = 6.0
private const val DETAIL_TOP = 7.5
private const val DETAIL_HEIGHT = 5.0
private const val SMALL_PT = 9.0
private const val TITLE_PT = 14.0

// Kalın Arial'de ortalama harf 0,6 em altındadır; kestirim bilerek cömerttir.
private const val GLYPH_EM = 0.65
private const val POINTS_PER_INCH = 72.0
private const val NAME_FIELD = "Ad soyad: ______________________"
private val DATE: DateTimeFormatter = DateTimeFormatter.ofPattern("dd.MM.yyyy")

/** Başlık tek satırdır; uzun başlıkta ad alanı ve her zaman ders adı ikinci satıra iner. */
internal class SheetHeader(
    private val options: SheetOptions,
    private val margin: Double,
    private val contentWidth: Double,
) {
    val items = mutableListOf<SheetItem>()
    var height = 0.0
        private set

    init {
        val any = listOf(options.title, options.subject, options.date).any { it != null }
        if (any || options.nameField || options.logo) build()
    }

    private fun build() {
        var left = margin
        var end = margin + contentWidth
        if (options.logo) {
            items.add(SheetItem.Logo(RectMm(margin, margin, LOGO, LOGO)))
            left += LOGO + SPACE
        }
        options.date?.let {
            end -= DATE_WIDTH
            row(TextKind.DATE, DATE.format(it), end, DATE_WIDTH, TextAlign.RIGHT)
            end -= SPACE
        }
        val lead = options.title ?: options.subject
        val leadWidth = lead?.let { estimate(it, if (options.title != null) TITLE_PT else SMALL_PT) } ?: 0.0
        val beside = options.nameField && left + leadWidth + SPACE <= end - NAME_WIDTH
        if (beside) {
            end -= NAME_WIDTH
            row(TextKind.NAME_FIELD, NAME_FIELD, end, NAME_WIDTH, TextAlign.RIGHT)
            end -= SPACE
        }
        lead?.let {
            val kind = if (options.title != null) TextKind.TITLE else TextKind.SUBJECT
            row(kind, it, left, end - left, TextAlign.LEFT)
        }
        val second = details(left, options.nameField && !beside)
        finish(second)
    }

    private fun details(
        left: Double,
        nameBelow: Boolean,
    ): Boolean {
        val subject = options.subject?.takeIf { options.title != null }
        val top = margin + DETAIL_TOP
        var end = margin + contentWidth
        if (nameBelow) {
            end -= NAME_WIDTH
            val rect = RectMm(end, top, NAME_WIDTH, DETAIL_HEIGHT)
            items.add(SheetItem.Text(TextKind.NAME_FIELD, NAME_FIELD, rect, SMALL_PT, TextAlign.RIGHT))
            end -= SPACE
        }
        subject?.let {
            val rect = RectMm(left, top, end - left, DETAIL_HEIGHT)
            items.add(SheetItem.Text(TextKind.SUBJECT, it, rect, SMALL_PT))
        }
        return nameBelow || subject != null
    }

    private fun finish(twoRows: Boolean) {
        val rule = if (twoRows) M.HEADER_RULE_TWO_ROWS_MM else M.HEADER_RULE_MM
        items.add(SheetItem.Line(LineKind.HEADER_RULE, RectMm(margin, margin + rule, contentWidth, 0.0)))
        height = rule + M.HEADER_CLEARANCE_MM
    }

    private fun row(
        kind: TextKind,
        text: String,
        x: Double,
        width: Double,
        align: TextAlign,
    ) {
        val size = if (kind == TextKind.TITLE) TITLE_PT else SMALL_PT
        val rect = RectMm(x, margin + ROW_TOP, width, ROW_HEIGHT)
        items.add(SheetItem.Text(kind, text, rect, size, align, bold = kind == TextKind.TITLE))
    }

    private fun estimate(
        text: String,
        sizePt: Double,
    ): Double = text.length * GLYPH_EM * sizePt * M.MM_PER_INCH / POINTS_PER_INCH
}
