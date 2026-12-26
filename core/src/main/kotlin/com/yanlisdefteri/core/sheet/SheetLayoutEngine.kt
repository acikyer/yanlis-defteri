package com.yanlisdefteri.core.sheet

import java.time.format.DateTimeFormatter
import com.yanlisdefteri.core.sheet.SheetMetrics as M

object SheetLayoutEngine {
    fun layout(
        questions: List<SheetQuestion>,
        options: SheetOptions,
    ): SheetPlan {
        val geometry = PageGeometry(options, questions.maxOfOrNull { it.number } ?: 0)
        val builder = BlockBuilder(geometry, options.captions)
        val pages = builder.paginate(builder.rows(questions.map(builder::block)))
        val placements = mutableListOf<Placement>()
        val sheets =
            pages.mapIndexed { index, rows ->
                val writer = PageWriter(geometry, index)
                writer.header(options)
                writer.body(rows)
                if (options.pageNumbers) writer.pageNumber(pages.size)
                placements.addAll(writer.placements)
                SheetPage(writer.items)
            }
        return SheetPlan(sheets, placements)
    }
}

private class PageWriter(
    private val geometry: PageGeometry,
    private val pageIndex: Int,
) {
    val items = mutableListOf<SheetItem>()
    val placements = mutableListOf<Placement>()

    fun header(options: SheetOptions) {
        if (!geometry.hasHeader) return
        val top = geometry.margin
        var left = geometry.margin
        val right = geometry.margin + geometry.contentWidth
        if (options.logo) {
            items.add(SheetItem.Logo(RectMm(left, top, LOGO, LOGO)))
            left += LOGO + SPACE
        }
        titleRow(options, left, right)
        detailRow(options, left, right)
        val rule = RectMm(geometry.margin, top + RULE_OFFSET, geometry.contentWidth, 0.0)
        items.add(SheetItem.Line(LineKind.HEADER_RULE, rule))
    }

    private fun titleRow(
        options: SheetOptions,
        left: Double,
        right: Double,
    ) {
        var end = right
        options.date?.let {
            end -= DATE_WIDTH
            val field = RectMm(end, geometry.margin, DATE_WIDTH, TITLE_HEIGHT)
            text(TextKind.DATE, DATE.format(it), field, SMALL_PT, TextAlign.RIGHT)
            end -= SPACE
        }
        options.title?.let {
            text(TextKind.TITLE, it, RectMm(left, geometry.margin, end - left, TITLE_HEIGHT), TITLE_PT)
        }
    }

    private fun detailRow(
        options: SheetOptions,
        left: Double,
        right: Double,
    ) {
        val top = geometry.margin + DETAIL_TOP
        var end = right
        if (options.nameField) {
            end -= NAME_WIDTH
            text(TextKind.NAME_FIELD, NAME_FIELD, RectMm(end, top, NAME_WIDTH, SMALL_HEIGHT), SMALL_PT)
            end -= SPACE
        }
        options.subject?.let {
            text(TextKind.SUBJECT, it, RectMm(left, top, end - left, SMALL_HEIGHT), SMALL_PT)
        }
    }

    fun body(rows: List<Row>) {
        val used = rows.sumOf { it.height } + geometry.rowGap * (rows.size - 1)
        val free = (geometry.bodyHeight - used).coerceAtLeast(0.0)
        val stretchRows = geometry.solution || geometry.cutout
        val extraHeight = if (stretchRows) free / rows.size else 0.0
        val extraGap = if (!stretchRows && rows.size > 1) free / (rows.size - 1) else 0.0
        var y = geometry.top
        for (row in rows) {
            val height = row.height + extraHeight
            row.blocks.forEachIndexed { column, block -> cell(block, column, y, height) }
            y += height + geometry.rowGap + extraGap
        }
    }

    private fun cell(
        block: Block,
        column: Int,
        y: Double,
        height: Double,
    ) {
        val left = geometry.margin + column * geometry.columnStep
        if (geometry.cutout) {
            val width = if (block.fullWidth) geometry.contentWidth else geometry.columnWidth
            items.add(SheetItem.CutBorder(RectMm(left, y, width, height)))
        }
        val x = left + geometry.padding
        val top = y + geometry.padding
        question(block, x, top)
        if (geometry.solution) solutionLines(x, top + block.height, y + height)
    }

    private fun question(
        block: Block,
        x: Double,
        y: Double,
    ) {
        val q = block.question
        val width = geometry.blockWidth(block.fullWidth)
        val number = RectMm(x, y, geometry.gutter, M.NUMBER_HEIGHT_MM)
        text(TextKind.QUESTION_NUMBER, "${q.number}.", number, NUMBER_PT, bold = true)
        val image = RectMm(x + geometry.gutter, y, block.imageWidth, block.imageHeight)
        items.add(SheetItem.Image(q.id, image))
        val footerTop = y + block.upperHeight
        if (q.qr) {
            val qr = RectMm(x + width - M.QR_MM, footerTop + M.QR_CLEARANCE_MM, M.QR_MM, M.QR_MM)
            items.add(SheetItem.Qr(q.id, qr))
        }
        block.caption?.let { caption ->
            val reserved = if (q.qr) M.QR_MM + M.QR_CLEARANCE_MM else 0.0
            val rect =
                RectMm(
                    image.x,
                    footerTop + block.footerHeight - M.CAPTION_HEIGHT_MM,
                    width - geometry.gutter - reserved,
                    M.CAPTION_HEIGHT_MM,
                )
            text(TextKind.CAPTION, caption, rect, CAPTION_PT)
        }
        placements.add(placement(block, image))
    }

    private fun placement(
        block: Block,
        image: RectMm,
    ): Placement {
        val dpi = block.question.pixelWidth / (image.width / M.MM_PER_INCH)
        val warnings =
            buildSet {
                if (dpi < SOFT_DPI) add(SheetWarning.LOW_DPI)
                if (dpi < MIN_DPI) add(SheetWarning.VERY_LOW_DPI)
                if (block.shrunk) add(SheetWarning.SHRUNK_TO_FIT)
            }
        return Placement(block.question.id, pageIndex, block.fullWidth, image, dpi, warnings)
    }

    private fun solutionLines(
        x: Double,
        from: Double,
        to: Double,
    ) {
        val left = x + geometry.gutter
        val width = geometry.margin + geometry.contentWidth - left
        var y = from + M.SOLUTION_LINE_SPACING_MM
        while (y <= to) {
            items.add(SheetItem.Line(LineKind.SOLUTION, RectMm(left, y, width, 0.0)))
            y += M.SOLUTION_LINE_SPACING_MM
        }
    }

    fun pageNumber(total: Int) {
        val top = M.PAGE_HEIGHT_MM - geometry.margin - PAGE_NUMBER_HEIGHT
        val rect = RectMm(geometry.margin, top, geometry.contentWidth, PAGE_NUMBER_HEIGHT)
        text(TextKind.PAGE_NUMBER, "${pageIndex + 1} / $total", rect, PAGE_NUMBER_PT, TextAlign.CENTER)
    }

    private fun text(
        kind: TextKind,
        value: String,
        rect: RectMm,
        sizePt: Double,
        align: TextAlign = TextAlign.LEFT,
        bold: Boolean = false,
    ) {
        items.add(SheetItem.Text(kind, value, rect, sizePt, align, bold))
    }

    private companion object {
        const val LOGO = 10.0
        const val SPACE = 4.0
        const val DATE_WIDTH = 22.0
        const val NAME_WIDTH = 60.0
        const val RULE_OFFSET = 12.0
        const val DETAIL_TOP = 6.5
        const val SMALL_HEIGHT = 5.0
        const val SMALL_PT = 9.0
        const val TITLE_HEIGHT = 6.0
        const val TITLE_PT = 14.0
        const val NUMBER_PT = 10.0
        const val CAPTION_PT = 7.5
        const val PAGE_NUMBER_HEIGHT = 4.0
        const val PAGE_NUMBER_PT = 8.0
        const val SOFT_DPI = 300.0
        const val MIN_DPI = 200.0
        const val NAME_FIELD = "Ad soyad: ______________________"
        val DATE: DateTimeFormatter = DateTimeFormatter.ofPattern("dd.MM.yyyy")
    }
}
