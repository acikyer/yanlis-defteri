package com.yanlisdefteri.core.sheet

import java.time.LocalDate

enum class SheetLayout { TWO_COLUMN, SOLUTION_SPACE, CUTOUT }

enum class QuestionSize(
    val displayName: String,
    val factor: Double,
) {
    SMALL("Küçük", factor = 0.85),
    NORMAL("Normal", 1.0),
    LARGE("Büyük", factor = 1.2),
}

data class SheetQuestion(
    val id: String,
    val pixelWidth: Int,
    val pixelHeight: Int,
    /** Medyan harf bileşeni yüksekliği; ölçülemediyse 0. */
    val textHeightPx: Double,
    val number: Int,
    val size: QuestionSize = QuestionSize.NORMAL,
    val caption: String? = null,
    val qr: Boolean = false,
)

/** [title], [subject] ve [date] null ise basılmaz. Sınır dışı kenar ve aralık değerleri kırpılır. */
data class SheetOptions(
    val layout: SheetLayout = SheetLayout.TWO_COLUMN,
    val marginMm: Double = 12.0,
    val gapMm: Double = 8.0,
    val title: String? = null,
    val date: LocalDate? = null,
    val subject: String? = null,
    val nameField: Boolean = false,
    val logo: Boolean = false,
    val pageNumbers: Boolean = false,
    val captions: Boolean = true,
)

/** Sol üst köşe sıfır noktasıdır; bütün ölçüler milimetredir. */
data class RectMm(
    val x: Double,
    val y: Double,
    val width: Double,
    val height: Double,
) {
    val right: Double get() = x + width
    val bottom: Double get() = y + height
}

enum class TextKind { TITLE, SUBJECT, NAME_FIELD, DATE, PAGE_NUMBER, QUESTION_NUMBER, CAPTION }

enum class TextAlign { LEFT, CENTER, RIGHT }

enum class LineKind { HEADER_RULE, SOLUTION, SEPARATOR }

sealed interface SheetItem {
    val rect: RectMm

    data class Image(
        val questionId: String,
        override val rect: RectMm,
    ) : SheetItem

    /** Metin [rect] içine sığdırılır; sığmazsa çizen taraf sonunu kısaltır. */
    data class Text(
        val kind: TextKind,
        val text: String,
        override val rect: RectMm,
        val sizePt: Double,
        val align: TextAlign = TextAlign.LEFT,
        val bold: Boolean = false,
    ) : SheetItem

    data class Line(
        val kind: LineKind,
        override val rect: RectMm,
    ) : SheetItem

    data class Qr(
        val questionId: String,
        override val rect: RectMm,
    ) : SheetItem

    data class Logo(
        override val rect: RectMm,
    ) : SheetItem

    /** Kesikli çizgiyle çizilecek kart sınırı. */
    data class CutBorder(
        override val rect: RectMm,
    ) : SheetItem
}

enum class SheetWarning {
    /** 300 dpi altı: baskıda yumuşak çıkabilir. */
    LOW_DPI,

    /** 200 dpi altı: yeniden çekilmeli. */
    VERY_LOW_DPI,

    /** Sayfaya sığması için hedef yazı boyunun altına küçültüldü. */
    SHRUNK_TO_FIT,
}

data class Placement(
    val questionId: String,
    val pageIndex: Int,
    val fullWidth: Boolean,
    val imageRect: RectMm,
    val dpi: Double,
    val warnings: Set<SheetWarning>,
)

data class SheetPage(
    val items: List<SheetItem>,
)

data class SheetPlan(
    val pages: List<SheetPage>,
    val placements: List<Placement>,
)
