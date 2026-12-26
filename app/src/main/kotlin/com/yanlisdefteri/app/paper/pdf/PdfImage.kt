package com.yanlisdefteri.app.paper.pdf

enum class PdfImageFilter(
    val pdfName: String,
) {
    FLATE("FlateDecode"),
    JPEG("DCTDecode"),
}

/** Sıkıştırılmış görüntü verisi ve onu çözmek için gereken sözlük bilgisi. */
class PdfImage(
    val width: Int,
    val height: Int,
    val colorSpace: String,
    val bitsPerComponent: Int,
    val filter: PdfImageFilter,
    val data: ByteArray,
    val decodeParms: String? = null,
) {
    fun dictionary(): String =
        "/Type /XObject /Subtype /Image /Width $width /Height $height /ColorSpace $colorSpace " +
            "/BitsPerComponent $bitsPerComponent /Filter /${filter.pdfName}" +
            decodeParms?.let { " /DecodeParms << $it >>" }.orEmpty()
}
