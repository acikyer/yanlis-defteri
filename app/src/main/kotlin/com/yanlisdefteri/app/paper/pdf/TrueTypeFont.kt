package com.yanlisdefteri.app.paper.pdf

import java.nio.ByteBuffer

private const val TABLE_COUNT_AT = 4
private const val DIRECTORY_AT = 12
private const val DIRECTORY_ENTRY = 16
private const val DIRECTORY_OFFSET_AT = 8
private const val DIRECTORY_LENGTH_AT = 12
private const val TAG_LENGTH = 4
private const val UNITS_PER_EM_AT = 18
private const val BOUNDS_AT = 36
private const val BOUNDS_COUNT = 4
private const val LOCA_FORMAT_AT = 50
private const val ASCENT_AT = 4
private const val DESCENT_AT = 6
private const val METRIC_COUNT_AT = 34
private const val GLYPH_COUNT_AT = 4
private const val CAP_HEIGHT_AT = 88
private const val METRIC_SIZE = 4
private const val UNSIGNED_SHORT = 0xFFFF

/** PDF'e gömmek için gereken TrueType tablolarını okur. */
class TrueTypeFont(
    private val data: ByteArray,
) {
    private val buffer = ByteBuffer.wrap(data)
    private val tables: Map<String, Pair<Int, Int>> = readDirectory()

    val unitsPerEm = u16(start("head") + UNITS_PER_EM_AT)
    val bounds = List(BOUNDS_COUNT) { s16(start("head") + BOUNDS_AT + it * 2) }
    val ascent = s16(start("hhea") + ASCENT_AT)
    val descent = s16(start("hhea") + DESCENT_AT)
    val capHeight = s16(start("OS/2") + CAP_HEIGHT_AT)
    val glyphCount = u16(start("maxp") + GLYPH_COUNT_AT)
    private val metricCount = u16(start("hhea") + METRIC_COUNT_AT)
    private val longLoca = s16(start("head") + LOCA_FORMAT_AT) != 0
    private val characterMap = readCharacterMap(data, start("cmap"))

    fun glyphId(codePoint: Int): Int = characterMap[codePoint] ?: 0

    fun advance(glyphId: Int): Int = u16(start("hmtx") + minOf(glyphId, metricCount - 1) * METRIC_SIZE)

    fun table(tag: String): ByteArray? = tables[tag]?.let { (offset, length) -> data.copyOfRange(offset, offset + length) }

    fun glyph(glyphId: Int): ByteArray {
        val glyf = start("glyf")
        return data.copyOfRange(glyf + glyphOffset(glyphId), glyf + glyphOffset(glyphId + 1))
    }

    private fun glyphOffset(glyphId: Int): Int {
        val loca = start("loca")
        return if (longLoca) buffer.getInt(loca + glyphId * Int.SIZE_BYTES) else u16(loca + glyphId * 2) * 2
    }

    private fun readDirectory(): Map<String, Pair<Int, Int>> =
        List(u16(TABLE_COUNT_AT)) { index ->
            val entry = DIRECTORY_AT + index * DIRECTORY_ENTRY
            val tag = String(data, entry, TAG_LENGTH, Charsets.ISO_8859_1)
            tag to (buffer.getInt(entry + DIRECTORY_OFFSET_AT) to buffer.getInt(entry + DIRECTORY_LENGTH_AT))
        }.toMap()

    private fun start(tag: String): Int = requireNotNull(tables[tag]) { "Yazı tipinde $tag tablosu yok" }.first

    private fun u16(at: Int): Int = buffer.getShort(at).toInt() and UNSIGNED_SHORT

    private fun s16(at: Int): Int = buffer.getShort(at).toInt()
}
