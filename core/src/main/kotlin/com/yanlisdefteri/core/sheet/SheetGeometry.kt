package com.yanlisdefteri.core.sheet

object SheetMetrics {
    const val PAGE_WIDTH_MM = 210.0
    const val PAGE_HEIGHT_MM = 297.0

    /** Arial benzeri kitap yazısında 10 puntonun medyan harf bileşeni yüksekliği. */
    const val TARGET_TEXT_HEIGHT_MM = 1.9
    const val MM_PER_INCH = 25.4
    const val MIN_MARGIN_MM = 5.0
    const val MAX_MARGIN_MM = 30.0
    const val MIN_GAP_MM = 8.0
    const val MAX_GAP_MM = 24.0

    const val NUMBER_GUTTER_MM = 6.0

    /** 10 punto kalın rakam yaklaşık 2 mm; nokta ve görselle ara için de 2 mm. */
    const val NUMBER_DIGIT_MM = 2.0
    const val NUMBER_HEIGHT_MM = 5.0
    const val QR_MM = 14.0

    /** Karekodun kendi sessiz bölgesi olduğundan görselin hemen altında başlayabilir. */
    const val QR_CLEARANCE_MM = 0.5
    const val QR_SIDE_GAP_MM = 2.0
    const val CAPTION_HEIGHT_MM = 3.5
    const val CAPTION_CLEARANCE_MM = 1.5
    const val SOLUTION_LINE_SPACING_MM = 8.0
    const val MIN_SOLUTION_MM = 32.0
    const val HEADER_RULE_MM = 10.0
    const val HEADER_RULE_TWO_ROWS_MM = 13.5
    const val HEADER_CLEARANCE_MM = 6.0
    const val FOOTER_HEIGHT_MM = 7.0

    /** Bu kadarlık küçülme gözle fark edilmez; soru boşuna tam genişliğe alınmaz. */
    const val WIDEN_TOLERANCE = 1.05
}

internal class PageGeometry(
    private val options: SheetOptions,
    largestNumber: Int = 0,
) {
    /** Bütün sorularda aynıdır; görsellerin sol kenarı hizalı kalır. */
    val gutter =
        maxOf(SheetMetrics.NUMBER_GUTTER_MM, (largestNumber.toString().length + 1) * SheetMetrics.NUMBER_DIGIT_MM)

    val margin = options.marginMm.coerceIn(SheetMetrics.MIN_MARGIN_MM, SheetMetrics.MAX_MARGIN_MM)
    val gap = options.gapMm.coerceIn(SheetMetrics.MIN_GAP_MM, SheetMetrics.MAX_GAP_MM)
    val cutout = options.layout == SheetLayout.CUTOUT
    val solution = options.layout == SheetLayout.SOLUTION_SPACE
    val contentWidth = SheetMetrics.PAGE_WIDTH_MM - 2 * margin

    val header = SheetHeader(options, margin, contentWidth)
    val top = margin + header.height
    val bottom =
        SheetMetrics.PAGE_HEIGHT_MM - margin -
            if (options.pageNumbers) SheetMetrics.FOOTER_HEIGHT_MM else 0.0
    val bodyHeight = bottom - top

    /** Kesilebilir düzende kart içi boşluk; komşu kartların içerikleri arası [gap] olur. */
    val padding = if (cutout) gap / 2 else 0.0
    val rowGap = if (cutout) 0.0 else gap

    val columnWidth = if (cutout) contentWidth / 2 else (contentWidth - gap) / 2
    val columnStep = if (cutout) columnWidth else columnWidth + gap

    fun blockWidth(fullWidth: Boolean): Double = (if (fullWidth) contentWidth else columnWidth) - 2 * padding

    fun separator(y: Double): RectMm = RectMm(margin, y, contentWidth, 0.0)
}
