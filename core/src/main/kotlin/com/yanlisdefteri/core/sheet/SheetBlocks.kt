package com.yanlisdefteri.core.sheet

import com.yanlisdefteri.core.sheet.SheetMetrics as M

internal data class Block(
    val question: SheetQuestion,
    val fullWidth: Boolean,
    val imageWidth: Double,
    val imageHeight: Double,
    val footerHeight: Double,
    val caption: String?,
    val shrunk: Boolean,
) {
    /** Numara satırı çok basık görselden yüksek olabilir. */
    val upperHeight: Double get() = maxOf(imageHeight, M.NUMBER_HEIGHT_MM)
    val height: Double get() = upperHeight + footerHeight
}

internal data class Row(
    val blocks: List<Block>,
    val height: Double,
)

internal class BlockBuilder(
    private val geometry: PageGeometry,
    private val captions: Boolean,
) {
    fun block(question: SheetQuestion): Block {
        require(question.pixelWidth > 0 && question.pixelHeight > 0) { "Görsel boyutu geçersiz." }
        val caption = question.caption?.takeIf { captions && it.isNotBlank() }
        val footer = footerHeight(question.qr, caption != null)
        val columnImage = geometry.blockWidth(false) - geometry.gutter
        val fullImage = geometry.blockWidth(true) - geometry.gutter
        val natural = naturalWidth(question)
        val full = geometry.solution || (natural != null && natural > columnImage * M.WIDEN_TOLERANCE)
        val limit = if (full) fullImage else columnImage
        var width = if (natural != null) minOf(natural, limit) else limit * minOf(question.size.factor, 1.0)
        var shrunk = natural != null && natural > limit * M.WIDEN_TOLERANCE
        val aspect = question.pixelHeight.toDouble() / question.pixelWidth
        val maxHeight = geometry.bodyHeight - footer - 2 * geometry.padding
        if (width * aspect > maxHeight) {
            width = maxHeight / aspect
            shrunk = true
        }
        // Boyu yüzünden sütuna sığacak kadar küçülen soru tam satır harcamaz.
        val wide = full && (geometry.solution || width > columnImage)
        return Block(question, wide, width, width * aspect, footer, caption, shrunk)
    }

    private fun naturalWidth(question: SheetQuestion): Double? {
        val textHeight = question.textHeightPx
        if (!textHeight.isFinite() || textHeight <= 0) return null
        return question.pixelWidth * M.TARGET_TEXT_HEIGHT_MM * question.size.factor / textHeight
    }

    private fun footerHeight(
        qr: Boolean,
        caption: Boolean,
    ): Double =
        when {
            qr -> M.QR_CLEARANCE_MM + M.QR_MM
            caption -> M.CAPTION_CLEARANCE_MM + M.CAPTION_HEIGHT_MM
            else -> 0.0
        }

    fun rows(blocks: List<Block>): List<Row> {
        val rows = mutableListOf<Row>()
        var index = 0
        while (index < blocks.size) {
            val first = blocks[index]
            val second = blocks.getOrNull(index + 1)?.takeIf { !first.fullWidth && !it.fullWidth }
            rows.add(row(listOfNotNull(first, second)))
            index += if (second == null) 1 else 2
        }
        return rows
    }

    private fun row(blocks: List<Block>): Row {
        val content = blocks.maxOf { it.height } + 2 * geometry.padding
        val height =
            if (geometry.solution) {
                minOf(content + M.MIN_SOLUTION_MM, maxOf(content, geometry.bodyHeight))
            } else {
                content
            }
        return Row(blocks, height)
    }

    fun paginate(rows: List<Row>): List<List<Row>> {
        val pages = mutableListOf<MutableList<Row>>()
        var used = 0.0
        for (row in rows) {
            val needed = used + geometry.rowGap + row.height
            if (pages.isEmpty() || needed > geometry.bodyHeight + EPSILON) {
                pages.add(mutableListOf(row))
                used = row.height
            } else {
                pages.last().add(row)
                used = needed
            }
        }
        return pages
    }

    private companion object {
        const val EPSILON = 1e-6
    }
}
