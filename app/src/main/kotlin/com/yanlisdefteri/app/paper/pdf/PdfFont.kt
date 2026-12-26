package com.yanlisdefteri.app.paper.pdf

import java.nio.ByteBuffer
import java.text.Normalizer

private const val GLYPH_SPACE = 1000
private const val CMAP_BLOCK = 100
private const val HASH_FACTOR = 31
private const val TAG_LETTERS = 6
private const val ALPHABET = 26
private const val NONSYMBOLIC_FLAG = 32

/** Type0 / Identity-H olarak gömülen, kullanılan gliflere indirgenen yazı tipi. */
class PdfFont(
    data: ByteArray,
    private val postScriptName: String,
    val resourceName: String,
    private val stemV: Int,
    val objectId: Int,
) {
    private val font = TrueTypeFont(data)
    private val used = sortedMapOf<Int, Int>()

    val capHeightRatio: Float = font.capHeight.toFloat() / font.unitsPerEm
    val descentRatio: Float = -font.descent.toFloat() / font.unitsPerEm

    fun widthMm(
        text: String,
        sizePt: Float,
    ): Float = ptToMm(glyphs(text).sumOf { font.advance(it.first) } * sizePt / font.unitsPerEm)

    /** Metni glif numaralarına çevirir ve bunları alt kümeye ekler. */
    fun encode(text: String): String {
        val ids = glyphs(text)
        val bytes = ByteBuffer.allocate(ids.size * 2)
        ids.forEach { (glyph, codePoint) ->
            if (glyph !in used) used[glyph] = codePoint
            bytes.putShort(glyph.toShort())
        }
        return pdfHex(bytes.array())
    }

    private fun glyphs(text: String): List<Pair<Int, Int>> {
        val normalized = Normalizer.normalize(text, Normalizer.Form.NFC)
        return normalized.codePoints().toArray().map { codePoint ->
            val visible = if (Character.isISOControl(codePoint)) ' '.code else codePoint
            val glyph = font.glyphId(visible)
            if (glyph != 0) glyph to visible else font.glyphId('?'.code) to '?'.code
        }
    }

    fun writeTo(writer: PdfObjectWriter) {
        val descendantId = writer.reserve()
        val descriptorId = writer.reserve()
        val fileId = writer.reserve()
        val unicodeId = writer.reserve()
        val name = "${subsetTag()}+$postScriptName"
        writer.writeObject(
            objectId,
            "<< /Type /Font /Subtype /Type0 /BaseFont /$name /Encoding /Identity-H " +
                "/DescendantFonts [$descendantId 0 R] /ToUnicode $unicodeId 0 R >>",
        )
        val widths = used.keys.joinToString(" ") { "$it [${scaled(font.advance(it))}]" }
        writer.writeObject(
            descendantId,
            "<< /Type /Font /Subtype /CIDFontType2 /BaseFont /$name " +
                "/CIDSystemInfo << /Registry (Adobe) /Ordering (Identity) /Supplement 0 >> " +
                "/FontDescriptor $descriptorId 0 R /CIDToGIDMap /Identity /W [$widths] >>",
        )
        val box = font.bounds.joinToString(" ") { scaled(it).toString() }
        writer.writeObject(
            descriptorId,
            "<< /Type /FontDescriptor /FontName /$name /Flags $NONSYMBOLIC_FLAG /FontBBox [$box] " +
                "/ItalicAngle 0 /Ascent ${scaled(font.ascent)} /Descent ${scaled(font.descent)} " +
                "/CapHeight ${scaled(font.capHeight)} /StemV $stemV /FontFile2 $fileId 0 R >>",
        )
        val program = subsetTrueType(font, used.keys)
        writer.writeStream(fileId, "/Filter /FlateDecode /Length1 ${program.size}", deflate(program))
        writer.writeStream(unicodeId, "/Filter /FlateDecode", deflate(toUnicode().toByteArray(Charsets.US_ASCII)))
    }

    private fun scaled(units: Int): Int = Math.round(units.toFloat() * GLYPH_SPACE / font.unitsPerEm)

    private fun subsetTag(): String {
        var hash = used.keys.fold(postScriptName.hashCode().toLong()) { sum, id -> sum * HASH_FACTOR + id } and Long.MAX_VALUE
        return buildString {
            repeat(TAG_LETTERS) {
                append('A' + (hash % ALPHABET).toInt())
                hash /= ALPHABET
            }
        }
    }

    private fun toUnicode(): String =
        buildString {
            append("/CIDInit /ProcSet findresource begin\n12 dict begin\nbegincmap\n")
            append("/CIDSystemInfo << /Registry (Adobe) /Ordering (UCS) /Supplement 0 >> def\n")
            append("/CMapName /Adobe-Identity-UCS def\n/CMapType 2 def\n")
            append("1 begincodespacerange\n<0000> <FFFF>\nendcodespacerange\n")
            used.entries.chunked(CMAP_BLOCK).forEach { block ->
                append("${block.size} beginbfchar\n")
                block.forEach { (glyph, codePoint) ->
                    val id = pdfHex(byteArrayOf((glyph shr Byte.SIZE_BITS).toByte(), glyph.toByte()))
                    val text = String(Character.toChars(codePoint)).toByteArray(Charsets.UTF_16BE)
                    append("$id ${pdfHex(text)}\n")
                }
                append("endbfchar\n")
            }
            append("endcmap\nCMapName currentdict /CMap defineresource pop\nend\nend\n")
        }
}
