package com.yanlisdefteri.app.paper

const val A4_WIDTH_MM = 210f
const val A4_HEIGHT_MM = 297f

/** Milimetre, başlangıç kâğıdın sol üst köşesi. */
data class MmRect(
    val left: Float,
    val top: Float,
    val width: Float,
    val height: Float,
) {
    val right: Float get() = left + width
    val bottom: Float get() = top + height
}

data class MmLine(
    val x1: Float,
    val y1: Float,
    val x2: Float,
    val y2: Float,
)

data class PlacedQuestion(
    /** [PaperRequest.items] içindeki sıra; basılan numara bunun bir fazlasıdır. */
    val index: Int,
    val number: MmRect,
    val image: MmRect,
    val source: MmRect?,
    val qrCode: MmRect?,
    val solutionLines: List<MmLine>,
)

data class LaidOutPage(
    val questions: List<PlacedQuestion>,
    val header: MmRect?,
    val footer: MmRect?,
    val separators: List<MmLine>,
    val cutLines: List<MmLine>,
)

/** Yerleşim hesabı core modülündedir; uygulama yalnız bu arayüzü görür. */
fun interface PaperLayoutEngine {
    fun layOut(request: PaperRequest): List<LaidOutPage>
}
