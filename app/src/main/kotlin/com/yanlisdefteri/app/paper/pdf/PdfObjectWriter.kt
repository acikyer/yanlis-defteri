package com.yanlisdefteri.app.paper.pdf

import java.io.OutputStream

private const val XREF_OFFSET_DIGITS = 10

/** Nesneleri geldikçe akışa yazar; bellekte yalnız konumlarını tutar. */
class PdfObjectWriter(
    private val output: OutputStream,
) {
    private var position = 0L
    private val offsets = mutableListOf<Long?>()

    init {
        write("%PDF-1.7\n")
        // İkili içerik işareti: aktarım araçları dosyayı metin sanmasın.
        write("%\u00E2\u00E3\u00CF\u00D3\n")
    }

    fun reserve(): Int {
        offsets.add(null)
        return offsets.size
    }

    fun writeObject(
        id: Int,
        body: String,
    ) {
        offsets[id - 1] = position
        write("$id 0 obj\n$body\nendobj\n")
    }

    fun writeStream(
        id: Int,
        dictionary: String,
        data: ByteArray,
    ) {
        offsets[id - 1] = position
        write("$id 0 obj\n<< $dictionary /Length ${data.size} >>\nstream\n")
        writeBytes(data)
        write("\nendstream\nendobj\n")
    }

    fun finish(
        catalogId: Int,
        infoId: Int,
    ) {
        val start = position
        write("xref\n0 ${offsets.size + 1}\n0000000000 65535 f \n")
        offsets.forEach { offset ->
            val value = checkNotNull(offset) { "Yazılmamış PDF nesnesi var" }
            write("${value.toString().padStart(XREF_OFFSET_DIGITS, '0')} 00000 n \n")
        }
        write("trailer\n<< /Size ${offsets.size + 1} /Root $catalogId 0 R /Info $infoId 0 R >>\n")
        write("startxref\n$start\n%%EOF\n")
        output.flush()
    }

    private fun write(text: String) = writeBytes(text.toByteArray(Charsets.ISO_8859_1))

    private fun writeBytes(bytes: ByteArray) {
        output.write(bytes)
        position += bytes.size
    }
}
