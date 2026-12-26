package com.yanlisdefteri.app.paper.image

private const val WHITE = 0xFFFFFF
private const val PAPER_LEVEL = 240
private const val NOISE_LEVEL = 230
private const val PAPER_CHROMA = 14
private const val STRONG_CHROMA = 48
private const val STRONG_SHARE = 0.0002
private const val MILD_CHROMA = 20
private const val MILD_SHARE = 0.01

/** Kâğıt zeminindeki açık gürültüyü tam beyaz yapar; koyu çizgi ve noktalara dokunmaz. */
fun whitenPaper(raster: Raster) {
    val pixels = raster.pixels
    for (index in pixels.indices) {
        if (isPaper(pixels[index], PAPER_LEVEL)) pixels[index] = WHITE
    }
    // Biraz daha koyu lekeler yalnız dört yanı da beyazsa silinir; harf kenarları korunur.
    for (index in pixels.indices) {
        if (pixels[index] != WHITE && isPaper(pixels[index], NOISE_LEVEL) && isSurroundedByWhite(raster, index)) {
            pixels[index] = WHITE
        }
    }
}

private fun isPaper(
    color: Int,
    level: Int,
): Boolean = minOf(red(color), green(color), blue(color)) >= level && chroma(color) <= PAPER_CHROMA

private fun isSurroundedByWhite(
    raster: Raster,
    index: Int,
): Boolean {
    val x = index % raster.width
    val y = index / raster.width
    val inside = x > 0 && y > 0 && x < raster.width - 1 && y < raster.height - 1
    return inside &&
        intArrayOf(index - 1, index + 1, index - raster.width, index + raster.width).all { raster.pixels[it] == WHITE }
}

/** Küçük ama canlı işaretler (kırmızı kalem) de, geniş soluk renkler de renk sayılır. */
fun hasRealColor(raster: Raster): Boolean {
    var strong = 0
    var mild = 0
    for (color in raster.pixels) {
        val value = chroma(color)
        if (value > STRONG_CHROMA) strong++
        if (value > MILD_CHROMA) mild++
    }
    return strong > raster.pixels.size * STRONG_SHARE || mild > raster.pixels.size * MILD_SHARE
}
