package com.yanlisdefteri.app.paper.image

import com.yanlisdefteri.app.paper.pdf.PdfImage
import com.yanlisdefteri.app.paper.pdf.PdfImageFilter
import com.yanlisdefteri.app.paper.pdf.pdfHex

private const val PREDICTOR = 15
private const val DEEP = 8
private const val SHALLOW = 4
private const val SHALLOW_LEVELS = 16
private const val SHALLOW_STEP = 17
private const val RGB_PARTS = 3
private const val MAX_PALETTE = 256
private const val MIDTONE_LOW = 48
private const val MIDTONE_HIGH = 207
private const val MIDTONE_SHARE = 0.08

/** Yazı ağırlıklı gri görüntüde 16 ton yeter; tonlu çizim ve fotoğrafta 256 ton korunur. */
fun encodeGray(raster: Raster): PdfImage {
    val levels = IntArray(raster.pixels.size) { luminance(raster.pixels[it]) }
    val midtones = levels.count { it in MIDTONE_LOW..MIDTONE_HIGH }
    val bits = if (midtones < levels.size * MIDTONE_SHARE) SHALLOW else DEEP
    if (bits == SHALLOW) {
        for (index in levels.indices) levels[index] = (levels[index] + SHALLOW_STEP / 2) / SHALLOW_STEP
    }
    return flateImage(raster, "/DeviceGray", bits, 1, pack(levels, raster.width, bits))
}

/** En çok 256 renkli görüntüyü kayıpsız paletle kodlar; daha çok renk varsa null. */
fun encodePalette(raster: Raster): PdfImage? {
    val palette = LinkedHashMap<Int, Int>()
    val indices = IntArray(raster.pixels.size)
    for (position in raster.pixels.indices) {
        val color = raster.pixels[position]
        indices[position] = palette[color] ?: palette.size.also { palette[color] = it }
        if (palette.size > MAX_PALETTE) return null
    }
    val bits = if (palette.size <= SHALLOW_LEVELS) SHALLOW else DEEP
    val table = ByteArray(palette.size * RGB_PARTS)
    palette.entries.forEach { (color, index) -> putRgb(table, index * RGB_PARTS, color) }
    val colorSpace = "[/Indexed /DeviceRGB ${palette.size - 1} ${pdfHex(table)}]"
    return flateImage(raster, colorSpace, bits, 1, pack(indices, raster.width, bits))
}

fun encodeRgb(raster: Raster): PdfImage {
    val data = ByteArray(raster.pixels.size * RGB_PARTS)
    raster.pixels.forEachIndexed { index, color -> putRgb(data, index * RGB_PARTS, color) }
    val samples = Samples(data, raster.width * RGB_PARTS, raster.height, RGB_PARTS)
    return flateImage(raster, "/DeviceRGB", DEEP, RGB_PARTS, samples)
}

private fun putRgb(
    target: ByteArray,
    at: Int,
    color: Int,
) {
    target[at] = red(color).toByte()
    target[at + 1] = green(color).toByte()
    target[at + 2] = blue(color).toByte()
}

private fun pack(
    values: IntArray,
    width: Int,
    bits: Int,
): Samples {
    val rowBytes = (width * bits + DEEP - 1) / DEEP
    val rows = values.size / width
    val data = ByteArray(rowBytes * rows)
    val perByte = DEEP / bits
    for (index in values.indices) {
        val column = index % width
        val at = index / width * rowBytes + column / perByte
        val shift = DEEP - bits * (column % perByte + 1)
        data[at] = (data[at].toInt() or (values[index] shl shift)).toByte()
    }
    return Samples(data, rowBytes, rows, 1)
}

private fun flateImage(
    raster: Raster,
    colorSpace: String,
    bits: Int,
    colors: Int,
    samples: Samples,
) = PdfImage(
    width = raster.width,
    height = raster.height,
    colorSpace = colorSpace,
    bitsPerComponent = bits,
    filter = PdfImageFilter.FLATE,
    data = compressWithPredictor(samples),
    decodeParms = "/Predictor $PREDICTOR /Colors $colors /BitsPerComponent $bits /Columns ${raster.width}",
)
