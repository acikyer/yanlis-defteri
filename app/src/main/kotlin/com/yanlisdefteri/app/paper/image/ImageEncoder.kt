package com.yanlisdefteri.app.paper.image

import com.yanlisdefteri.app.paper.pdf.PdfImage
import com.yanlisdefteri.app.paper.pdf.PdfImageFilter

// Kayıpsız kodlama JPEG'den en çok bu kadar büyükse yine de yeğlenir.
private const val LOSSLESS_TOLERANCE = 1.2
private const val GRAY_JPEG_GAIN = 0.6

fun interface JpegCompressor {
    fun compress(raster: Raster): ByteArray
}

/** Görünür kayıp olmadan en küçük kodlamayı seçer. */
fun encodeForPrint(
    raster: Raster,
    jpeg: JpegCompressor,
): PdfImage {
    whitenPaper(raster)
    return if (hasRealColor(raster)) encodeColor(raster, jpeg) else encodeColorless(raster, jpeg)
}

private fun encodeColorless(
    raster: Raster,
    jpeg: JpegCompressor,
): PdfImage {
    val gray = encodeGray(raster)
    // Yalnız tonlu (fotoğraf benzeri) gri görüntüde JPEG belirgin kazanç sağlayabilir.
    if (gray.bitsPerComponent < Byte.SIZE_BITS) return gray
    val compressed = jpegImage(raster, jpeg)
    return if (compressed.data.size < gray.data.size * GRAY_JPEG_GAIN) compressed else gray
}

private fun encodeColor(
    raster: Raster,
    jpeg: JpegCompressor,
): PdfImage {
    val lossless = encodePalette(raster) ?: encodeRgb(raster)
    val compressed = jpegImage(raster, jpeg)
    return if (lossless.data.size <= compressed.data.size * LOSSLESS_TOLERANCE) lossless else compressed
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
