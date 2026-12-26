package com.yanlisdefteri.app.paper.image

import com.yanlisdefteri.app.paper.pdf.PdfImage
import com.yanlisdefteri.app.paper.pdf.PdfImageFilter
import com.yanlisdefteri.app.paper.pdf.pdfHex
import kotlin.math.abs

private const val PREDICTOR = 15
private const val DEEP = 8
private const val SHALLOW = 4
private const val SHALLOW_LEVELS = 16
private const val SHALLOW_STEP = 17
private const val RGB_PARTS = 3
private const val MAX_PALETTE = 256
private const val GRAY_LEVELS = 256
private const val MIDTONE_LOW = 48
private const val MIDTONE_HIGH = 207
private const val MIDTONE_SHARE = 0.08
private const val TINT_HIGH = 246
private const val TINT_SHARE = 0.03
private const val TINT_LEVEL_SHARE = 0.001
private const val TINT_DISTINCT = 8

// Komşularıyla en çok bu kadar ayrışan ara ton "düz alan"dır; 4 bitte benek benek iki tona bölünür.
private const val FLAT_STEP = 4
private const val FLAT_SHARE = 0.005

/** Yazı ağırlıklı gri görüntüde 16 ton yeter; tonlu çizim, açık gölge ve fotoğrafta 256 ton korunur. */
fun encodeGray(
    raster: Raster,
    checkpoint: Checkpoint = {},
): PdfImage {
    val bits = if (needsDeepGray(raster)) DEEP else SHALLOW
    val level: (Int) -> Int =
        if (bits == DEEP) {
            { luminance(raster.pixels[it]) }
        } else {
            { (luminance(raster.pixels[it]) + SHALLOW_STEP / 2) / SHALLOW_STEP }
        }
    val samples = packed(raster, bits, adaptive = bits == DEEP, level)
    return flateImage(raster, "/DeviceGray", bits, 1, compressWithPredictor(samples, checkpoint))
}

private fun needsDeepGray(raster: Raster): Boolean {
    val histogram = IntArray(GRAY_LEVELS)
    for (color in raster.pixels) histogram[luminance(color)]++
    val total = raster.pixels.size
    val midtones = (MIDTONE_LOW..MIDTONE_HIGH).sumOf { histogram[it] }
    val tints = (MIDTONE_HIGH + 1..TINT_HIGH).map { histogram[it] }
    val gradient = tints.sum() >= total * TINT_SHARE && tints.count { it >= total * TINT_LEVEL_SHARE } >= TINT_DISTINCT
    return midtones >= total * MIDTONE_SHARE || gradient || hasFlatTones(raster)
}

// Yazı kenarındaki yumuşatma pikselleri sağındaki ya da altındakinden keskin ayrılır; sayılmaz.
private fun hasFlatTones(raster: Raster): Boolean {
    val needed = raster.pixels.size * FLAT_SHARE
    var flat = 0
    for (y in 0 until raster.height - 1) {
        for (x in 0 until raster.width - 1) {
            val at = y * raster.width + x
            val level = luminance(raster.pixels[at])
            if (level in MIDTONE_LOW..TINT_HIGH && isNear(level, raster.pixels[at + 1]) &&
                isNear(level, raster.pixels[at + raster.width])
            ) {
                flat++
            }
        }
        if (flat >= needed) return true
    }
    return false
}

private fun isNear(
    level: Int,
    color: Int,
): Boolean = abs(luminance(color) - level) <= FLAT_STEP

/** En çok 256 renkli görüntüyü kayıpsız paletle kodlar; daha çok renk varsa null. */
fun encodePalette(
    raster: Raster,
    checkpoint: Checkpoint = {},
): PdfImage? {
    val palette = LinkedHashMap<Int, Int>()
    var last = -1
    for (color in raster.pixels) {
        if (color == last) continue
        last = color
        if (color !in palette) palette[color] = palette.size
        if (palette.size > MAX_PALETTE) return null
    }
    val bits = if (palette.size <= SHALLOW_LEVELS) SHALLOW else DEEP
    val table = ByteArray(palette.size * RGB_PARTS)
    palette.entries.forEach { (color, index) -> putRgb(table, index * RGB_PARTS, color) }
    val colorSpace = "[/Indexed /DeviceRGB ${palette.size - 1} ${pdfHex(table)}]"
    var seen = -1
    var found = 0
    val samples =
        packed(raster, bits, adaptive = false) { position ->
            val color = raster.pixels[position]
            if (color != seen) {
                seen = color
                found = palette.getValue(color)
            }
            found
        }
    return flateImage(raster, colorSpace, bits, 1, compressWithPredictor(samples, checkpoint))
}

fun encodeRgb(
    raster: Raster,
    checkpoint: Checkpoint = {},
): PdfImage {
    val data = compressWithPredictor(rgbSamples(raster, raster.height) { it }, checkpoint)
    return flateImage(raster, "/DeviceRGB", DEEP, RGB_PARTS, data)
}

/** [rows] satırlık RGB akışı; [rowAt] akıştaki satırı görüntü satırına çevirir. */
internal fun rgbSamples(
    raster: Raster,
    rows: Int,
    rowAt: (Int) -> Int,
) = Samples(raster.width * RGB_PARTS, rows, RGB_PARTS, adaptive = true) { row, target ->
    val start = rowAt(row) * raster.width
    for (x in 0 until raster.width) putRgb(target, x * RGB_PARTS, raster.pixels[start + x])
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

private fun packed(
    raster: Raster,
    bits: Int,
    adaptive: Boolean,
    value: (Int) -> Int,
): Samples {
    val rowBytes = (raster.width * bits + DEEP - 1) / DEEP
    val perByte = DEEP / bits
    return Samples(rowBytes, raster.height, 1, adaptive) { row, target ->
        target.fill(0)
        val start = row * raster.width
        for (column in 0 until raster.width) {
            val at = column / perByte
            val shift = DEEP - bits * (column % perByte + 1)
            target[at] = (target[at].toInt() or (value(start + column) shl shift)).toByte()
        }
    }
}

private fun flateImage(
    raster: Raster,
    colorSpace: String,
    bits: Int,
    colors: Int,
    data: ByteArray,
) = PdfImage(
    width = raster.width,
    height = raster.height,
    colorSpace = colorSpace,
    bitsPerComponent = bits,
    filter = PdfImageFilter.FLATE,
    data = data,
    decodeParms = "/Predictor $PREDICTOR /Colors $colors /BitsPerComponent $bits /Columns ${raster.width}",
)
