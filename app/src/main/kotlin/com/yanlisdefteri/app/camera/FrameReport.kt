package com.yanlisdefteri.app.camera

/** Sıra, uyarı önceliğidir. */
enum class FrameHint { DARK, GLARE, SMALL_TEXT, TILTED, NO_TEXT, READY }

data class FramePoint(
    val x: Float,
    val y: Float,
)

/** Köşeler dik çevrilmiş karenin pikselidir; sıra sol üst, sağ üst, sağ alt, sol alt. */
data class FrameReport(
    val hint: FrameHint,
    val corners: List<FramePoint>,
    val width: Int,
    val height: Int,
)
