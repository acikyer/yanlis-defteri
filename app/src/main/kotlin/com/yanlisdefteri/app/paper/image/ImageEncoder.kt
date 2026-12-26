package com.yanlisdefteri.app.paper.image

import com.yanlisdefteri.app.paper.pdf.PdfImage
import com.yanlisdefteri.app.paper.pdf.PdfImageFilter

// Kayıpsız kodlama JPEG'den en çok bu kadar büyükse yine de yeğlenir.
private const val LOSSLESS_TOLERANCE = 1.2
private const val GRAY_JPEG_GAIN = 0.6

// Örneklemde kayıpsız bu kadar büyük çıkarsa görüntü fotoğraf benzeridir; tamamı denenmez.
private const val PHOTO_RATIO = 1.5
private const val BAND_ROWS = 16
private const val BAND_PERIOD = 160

fun interface JpegCompressor {
    fun compress(raster: Raster): ByteArray
}

/** Görünür kayıp olmadan en küçük kodlamayı seçer. */
fun encodeForPrint(
    raster: Raster,
    jpeg: JpegCompressor,
    checkpoint: Checkpoint = {},
): PdfImage {
    whitenPaper(raster, checkpoint)
    checkpoint()
    return if (hasRealColor(raster)) encodeColor(raster, jpeg, checkpoint) else encodeColorless(raster, jpeg, checkpoint)
}

private fun encodeColorless(
    raster: Raster,
    jpeg: JpegCompressor,
    checkpoint: Checkpoint,
): PdfImage {
    val gray = encodeGray(raster, checkpoint)
    // Yalnız tonlu (fotoğraf benzeri) gri görüntüde JPEG belirgin kazanç sağlayabilir.
    if (gray.bitsPerComponent < Byte.SIZE_BITS) return gray
    checkpoint()
    val compressed = jpegImage(raster, jpeg)
    return if (compressed.data.size < gray.data.size * GRAY_JPEG_GAIN) compressed else gray
}

private fun encodeColor(
    raster: Raster,
    jpeg: JpegCompressor,
    checkpoint: Checkpoint,
): PdfImage {
    val palette = encodePalette(raster, checkpoint)
    checkpoint()
    val compressed = jpegImage(raster, jpeg)
    checkpoint()
    if (palette == null && looksPhotographic(raster, compressed.data.size, checkpoint)) return compressed
    val lossless = palette ?: encodeRgb(raster, checkpoint)
    return if (lossless.data.size <= compressed.data.size * LOSSLESS_TOLERANCE) lossless else compressed
}

/** Eşit aralıklı satır şeritlerini sıkıştırıp kayıpsız boyutu kestirir. */
private fun looksPhotographic(
    raster: Raster,
    jpegSize: Int,
    checkpoint: Checkpoint,
): Boolean {
    val bands = raster.height / BAND_PERIOD
    if (bands < 2) return false
    val rows = bands * BAND_ROWS
    val sample = rgbSamples(raster, rows) { it / BAND_ROWS * BAND_PERIOD + it % BAND_ROWS }
    val estimate = compressWithPredictor(sample, checkpoint).size.toLong() * raster.height / rows
    return estimate > jpegSize * PHOTO_RATIO
}

private fun jpegImage(
    raster: Raster,
    jpeg: JpegCompressor,
) = PdfImage(
    width = raster.width,
    height = raster.height,
    colorSpace = "/DeviceRGB",
    bitsPerComponent = Byte.SIZE_BITS,
    filter = PdfImageFilter.JPEG,
    data = jpeg.compress(raster),
)
