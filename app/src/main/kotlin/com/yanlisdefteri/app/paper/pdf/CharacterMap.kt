package com.yanlisdefteri.app.paper.pdf

import java.nio.ByteBuffer

private const val SUBTABLE_COUNT_AT = 2
private const val RECORDS_AT = 4
private const val RECORD_SIZE = 8
private const val WINDOWS_PLATFORM = 3
private const val UNICODE_BMP = 1
private const val SEGMENTED_FORMAT = 4
private const val SEGMENT_COUNT_AT = 6
private const val END_CODES_AT = 14
private const val UNSIGNED_SHORT = 0xFFFF

/** Windows Unicode (biçim 4) cmap tablosunu kod noktası -> glif eşlemesine çevirir. */
internal fun readCharacterMap(
    data: ByteArray,
    cmapStart: Int,
): Map<Int, Int> {
    val buffer = ByteBuffer.wrap(data)

    fun u16(at: Int): Int = buffer.getShort(at).toInt() and UNSIGNED_SHORT

    val record =
        (0 until u16(cmapStart + SUBTABLE_COUNT_AT))
            .map { cmapStart + RECORDS_AT + it * RECORD_SIZE }
            .firstOrNull { u16(it) == WINDOWS_PLATFORM && u16(it + 2) == UNICODE_BMP }
    val table = cmapStart + buffer.getInt(requireNotNull(record) { "Yazı tipinde Unicode eşlemesi yok" } + Int.SIZE_BYTES)
    require(u16(table) == SEGMENTED_FORMAT) { "Desteklenmeyen cmap biçimi" }

    val segments = Segments(table, u16(table + SEGMENT_COUNT_AT))
    val map = HashMap<Int, Int>()
    for (segment in 0 until segments.doubleCount step 2) {
        val delta = u16(segments.deltas + segment)
        val rangeAt = segments.rangeOffsets + segment
        val rangeOffset = u16(rangeAt)
        val first = u16(segments.starts + segment)
        for (code in first..minOf(u16(segments.ends + segment), UNSIGNED_SHORT - 1)) {
            val raw = if (rangeOffset == 0) code else u16(rangeAt + rangeOffset + (code - first) * 2)
            // Dizi üzerinden okunan 0 "glif yok" demektir; fark eklenmez.
            val glyph = if (rangeOffset != 0 && raw == 0) 0 else (raw + delta) and UNSIGNED_SHORT
            map.putGlyph(code, glyph)
        }
    }
    return map
}

private fun MutableMap<Int, Int>.putGlyph(
    code: Int,
    glyph: Int,
) {
    if (glyph != 0) put(code, glyph)
}

/** Biçim 4'ün yan yana dizilerinin dosyadaki başlangıçları. */
private class Segments(
    table: Int,
    val doubleCount: Int,
) {
    val ends = table + END_CODES_AT
    val starts = ends + doubleCount + 2
    val deltas = starts + doubleCount
    val rangeOffsets = deltas + doubleCount
}
