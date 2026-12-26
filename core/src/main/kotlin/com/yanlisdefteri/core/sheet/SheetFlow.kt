package com.yanlisdefteri.core.sheet

internal data class Cell(
    val block: Block,
    val column: Int,
    val top: Double,
    val height: Double,
)

internal class PageContent {
    val cells = mutableListOf<Cell>()
    val separators = mutableListOf<RectMm>()
}

private const val EPSILON = 1e-6

internal fun paginate(
    blocks: List<Block>,
    geometry: PageGeometry,
): List<PageContent> =
    if (geometry.solution || geometry.cutout) rowPages(blocks, geometry) else ColumnFlow(geometry).pages(blocks)

/** Dar sorular numara sırasıyla önce sol, sonra sağ sütundan aşağı akar; geniş soru iki sütunu kaplar. */
private class ColumnFlow(
    private val geometry: PageGeometry,
) {
    private val pages = mutableListOf<PageContent>()

    // Gövdenin üstünden ölçülen dolu yükseklik; 0 ise sayfa boştur.
    private var used = 0.0
    private val start: Double get() = if (used == 0.0) 0.0 else used + geometry.rowGap

    fun pages(blocks: List<Block>): List<PageContent> {
        if (blocks.isNotEmpty()) newPage()
        var index = 0
        while (index < blocks.size) {
            if (blocks[index].fullWidth) {
                wide(blocks[index])
                index++
            } else {
                val run = blocks.drop(index).takeWhile { !it.fullWidth }
                narrow(run)
                index += run.size
            }
        }
        return pages
    }

    private fun wide(block: Block) {
        if (start + block.height > geometry.bodyHeight + EPSILON) newPage()
        separate()
        val top = start
        pages.last().cells.add(Cell(block, 0, geometry.top + top, block.height))
        used = top + block.height
    }

    private fun narrow(run: List<Block>) {
        var rest = run
        while (rest.isNotEmpty()) {
            val free = geometry.bodyHeight - start
            val balanced = balancedSplit(rest, free)
            val left = balanced ?: fitting(rest, free)
            if (left == 0) {
                newPage()
                continue
            }
            val right = if (balanced != null) rest.size - left else fitting(rest.drop(left), free)
            separate()
            val top = start
            val first = column(rest.subList(0, left), 0, top)
            val second = column(rest.subList(left, left + right), 1, top)
            used = top + maxOf(first, second)
            rest = rest.drop(left + right)
            if (rest.isNotEmpty()) newPage()
        }
    }

    /** Hepsi bu sayfaya sığıyorsa iki sütunu en eşit bölen sol sütun sayısı, sığmıyorsa null. */
    private fun balancedSplit(
        blocks: List<Block>,
        free: Double,
    ): Int? =
        (blocks.size downTo 1)
            .map { it to maxOf(height(blocks.subList(0, it)), height(blocks.subList(it, blocks.size))) }
            .filter { it.second <= free + EPSILON }
            .minByOrNull { it.second }
            ?.first

    private fun fitting(
        blocks: List<Block>,
        free: Double,
    ): Int = (blocks.size downTo 1).firstOrNull { height(blocks.subList(0, it)) <= free + EPSILON } ?: 0

    private fun height(blocks: List<Block>): Double =
        if (blocks.isEmpty()) 0.0 else blocks.sumOf { it.height } + geometry.rowGap * (blocks.size - 1)

    private fun column(
        blocks: List<Block>,
        column: Int,
        top: Double,
    ): Double {
        var y = geometry.top + top
        blocks.forEachIndexed { index, block ->
            if (index > 0) {
                val x = geometry.margin + column * geometry.columnStep
                pages.last().separators.add(RectMm(x, y - geometry.rowGap / 2, geometry.columnWidth, 0.0))
            }
            pages.last().cells.add(Cell(block, column, y, block.height))
            y += block.height + geometry.rowGap
        }
        return height(blocks)
    }

    private fun separate() {
        if (used > 0.0) pages.last().separators.add(geometry.separator(geometry.top + used + geometry.rowGap / 2))
    }

    private fun newPage() {
        pages.add(PageContent())
        used = 0.0
    }
}

private data class Row(
    val blocks: List<Block>,
    val height: Double,
)

/** Çözüm alanı ve kesilebilir düzen: satırlar sayfayı eşit payla doldurur. */
private fun rowPages(
    blocks: List<Block>,
    geometry: PageGeometry,
): List<PageContent> {
    val pages = mutableListOf<MutableList<Row>>()
    var used = 0.0
    for (row in rows(blocks, geometry)) {
        val needed = used + geometry.rowGap + row.height
        if (pages.isEmpty() || needed > geometry.bodyHeight + EPSILON) {
            pages.add(mutableListOf(row))
            used = row.height
        } else {
            pages.last().add(row)
            used = needed
        }
    }
    return pages.map { stretched(it, geometry) }
}

private fun rows(
    blocks: List<Block>,
    geometry: PageGeometry,
): List<Row> {
    val rows = mutableListOf<Row>()
    var index = 0
    while (index < blocks.size) {
        val first = blocks[index]
        val second = blocks.getOrNull(index + 1)?.takeIf { !first.fullWidth && !it.fullWidth }
        val group = listOfNotNull(first, second)
        val writing = if (geometry.solution) SheetMetrics.MIN_SOLUTION_MM else 0.0
        rows.add(Row(group, group.maxOf { it.height } + 2 * geometry.padding + writing))
        index += group.size
    }
    return rows
}

private fun stretched(
    rows: List<Row>,
    geometry: PageGeometry,
): PageContent {
    val content = PageContent()
    val used = rows.sumOf { it.height } + geometry.rowGap * (rows.size - 1)
    val extra = (geometry.bodyHeight - used).coerceAtLeast(0.0) / rows.size
    var y = geometry.top
    rows.forEachIndexed { index, row ->
        if (index > 0 && !geometry.cutout) content.separators.add(geometry.separator(y - geometry.rowGap / 2))
        val height = row.height + extra
        row.blocks.forEachIndexed { column, block -> content.cells.add(Cell(block, column, y, height)) }
        y += height + geometry.rowGap
    }
    return content
}
