package com.yanlisdefteri.core.sheet

import com.yanlisdefteri.core.sheet.SheetMetrics as M

object SheetLayoutEngine {
    fun layout(
        questions: List<SheetQuestion>,
        options: SheetOptions,
    ): SheetPlan {
        val geometry = PageGeometry(options, questions.maxOfOrNull { it.number } ?: 0)
        val builder = BlockBuilder(geometry, options.captions)
        val pages = paginate(questions.map(builder::block), geometry)
        val placements = mutableListOf<Placement>()
        val sheets =
            pages.mapIndexed { index, content ->
                val writer = PageWriter(geometry, index)
                writer.items.addAll(geometry.header.items)
                writer.body(content)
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

    fun body(content: PageContent) {
        content.cells.forEach(::cell)
        content.separators.forEach { items.add(SheetItem.Line(LineKind.SEPARATOR, it)) }
    }

    private fun cell(cell: Cell) {
        val block = cell.block
        val left = geometry.margin + cell.column * geometry.columnStep
        if (geometry.cutout) {
            val width = if (block.fullWidth) geometry.contentWidth else geometry.columnWidth
            items.add(SheetItem.CutBorder(RectMm(left, cell.top, width, cell.height)))
        }
        val x = left + geometry.padding
        val top = cell.top + geometry.padding
        question(block, x, top)
        if (geometry.solution) solutionLines(x, top + block.height, cell.top + cell.height)
    }

    private fun question(
        block: Block,
        x: Double,
        y: Double,
    ) {
        val number = RectMm(x, y, geometry.gutter, M.NUMBER_HEIGHT_MM)
        text(TextKind.QUESTION_NUMBER, "${block.question.number}.", number, NUMBER_PT, bold = true)
        val image = RectMm(x + geometry.gutter, y, block.imageWidth, block.imageHeight)
        items.add(SheetItem.Image(block.question.id, image))
        val right = x + geometry.blockWidth(block.fullWidth)
        if (block.question.qr) qr(block, right, y)
        block.caption?.let { caption(block, it, image, right) }
        placements.add(placement(block, image))
    }

    private fun qr(
        block: Block,
        right: Double,
        y: Double,
    ) {
        val top =
            if (block.sideQr) {
                y + (block.imageHeight - M.QR_MM).coerceAtLeast(0.0)
            } else {
                y + block.upperHeight + M.QR_CLEARANCE_MM
            }
        items.add(SheetItem.Qr(block.question.id, RectMm(right - M.QR_MM, top, M.QR_MM, M.QR_MM)))
    }

    private fun caption(
        block: Block,
        value: String,
        image: RectMm,
        right: Double,
    ) {
        val clear = !block.question.qr || (block.sideQr && block.imageHeight >= M.QR_MM)
        val end = if (clear) right else right - M.QR_MM - M.QR_SIDE_GAP_MM
        val top = image.y + block.upperHeight + M.CAPTION_CLEARANCE_MM
        val rect = RectMm(image.x, top, end - image.x, M.CAPTION_HEIGHT_MM)
        text(TextKind.CAPTION, value, rect, CAPTION_PT)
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
        while (y <= to + LINE_SLACK) {
            items.add(SheetItem.Line(LineKind.SOLUTION, RectMm(left, minOf(y, to), width, 0.0)))
            y += M.SOLUTION_LINE_SPACING_MM
        }
    }

    fun pageNumber(total: Int) {
        val top = M.PAGE_HEIGHT_MM - geometry.margin - PAGE_NUMBER_HEIGHT
        if (!geometry.cutout) {
            val rule = geometry.separator(geometry.bottom + (top - geometry.bottom) / 2)
            items.add(SheetItem.Line(LineKind.SEPARATOR, rule))
        }
        val rect = RectMm(geometry.margin, top, geometry.contentWidth, PAGE_NUMBER_HEIGHT)
        text(TextKind.PAGE_NUMBER, "${pageIndex + 1} / $total", rect, PAGE_NUMBER_PT, TextAlign.RIGHT)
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
        const val NUMBER_PT = 10.0
        const val CAPTION_PT = 7.5
        const val PAGE_NUMBER_HEIGHT = 4.0
        const val PAGE_NUMBER_PT = 8.0
        const val SOFT_DPI = 300.0
        const val MIN_DPI = 200.0
        const val LINE_SLACK = 1e-6
    }
}
