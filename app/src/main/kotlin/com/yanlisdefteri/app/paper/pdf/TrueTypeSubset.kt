package com.yanlisdefteri.app.paper.pdf

import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer

private const val MORE_COMPONENTS = 0x20
private const val WORD_ARGUMENTS = 0x01
private const val HAS_SCALE = 0x08
private const val HAS_XY_SCALE = 0x40
private const val HAS_MATRIX = 0x80
private const val GLYPH_HEADER = 10
private const val UNSIGNED_SHORT = 0xFFFF
private const val SCALE_BYTES = 2
private const val XY_SCALE_BYTES = 4
private const val MATRIX_BYTES = 8
private const val SFNT_VERSION = 0x00010000
private const val SFNT_HEADER = 12
private const val RECORD_SIZE = 16
private const val ALIGNMENT = 4
private const val CHECKSUM_ADJUSTMENT_AT = 8
private const val CHECKSUM_MAGIC = 0xB1B0AFBA.toInt()
private const val LOCA_FORMAT_AT = 50

private val KEPT_TABLES = listOf("cvt ", "fpgm", "head", "hhea", "hmtx", "maxp", "prep")

/** Glif numaraları korunur; kullanılmayan gliflerin yalnız çizimleri atılır. */
fun subsetTrueType(
    font: TrueTypeFont,
    used: Set<Int>,
): ByteArray {
    val keep = withComponents(font, used + 0)
    val glyf = ByteArrayOutputStream()
    val loca = ByteBuffer.allocate((font.glyphCount + 1) * Int.SIZE_BYTES)
    for (id in 0 until font.glyphCount) {
        loca.putInt(glyf.size())
        if (id in keep) {
            glyf.write(font.glyph(id))
            while (glyf.size() % ALIGNMENT != 0) glyf.write(0)
        }
    }
    loca.putInt(glyf.size())

    val tables = sortedMapOf("glyf" to glyf.toByteArray(), "loca" to loca.array())
    KEPT_TABLES.forEach { tag -> font.table(tag)?.let { tables[tag] = it } }
    val head = ByteBuffer.wrap(requireNotNull(tables["head"]))
    head.putInt(CHECKSUM_ADJUSTMENT_AT, 0)
    head.putShort(LOCA_FORMAT_AT, 1)
    return assemble(tables)
}

private fun withComponents(
    font: TrueTypeFont,
    used: Set<Int>,
): Set<Int> {
    val keep = HashSet<Int>()
    val pending = ArrayDeque(used.filter { it in 0 until font.glyphCount })
    while (pending.isNotEmpty()) {
        val id = pending.removeLast()
        if (keep.add(id)) pending.addAll(components(font.glyph(id)))
    }
    return keep
}

private fun components(glyph: ByteArray): List<Int> {
    val data = ByteBuffer.wrap(glyph)
    // Negatif kontur sayısı bileşik glif demektir.
    if (glyph.size < GLYPH_HEADER || data.getShort(0) >= 0) return emptyList()
    val result = mutableListOf<Int>()
    var at = GLYPH_HEADER
    do {
        val flags = data.getShort(at).toInt() and UNSIGNED_SHORT
        result.add(data.getShort(at + 2).toInt() and UNSIGNED_SHORT)
        at += Int.SIZE_BYTES + if (flags and WORD_ARGUMENTS != 0) Int.SIZE_BYTES else 2
        at += transformBytes(flags)
    } while (flags and MORE_COMPONENTS != 0)
    return result
}

private fun transformBytes(flags: Int): Int =
    when {
        flags and HAS_SCALE != 0 -> SCALE_BYTES
        flags and HAS_XY_SCALE != 0 -> XY_SCALE_BYTES
        flags and HAS_MATRIX != 0 -> MATRIX_BYTES
        else -> 0
    }

private fun assemble(tables: Map<String, ByteArray>): ByteArray {
    val directorySize = SFNT_HEADER + tables.size * RECORD_SIZE
    val font = ByteBuffer.allocate(directorySize + tables.values.sumOf { padded(it.size) })
    val selector = Int.SIZE_BITS - 1 - Integer.numberOfLeadingZeros(tables.size)
    val searchRange = (1 shl selector) * RECORD_SIZE
    font.putInt(SFNT_VERSION)
    font.putShort(tables.size.toShort())
    font.putShort(searchRange.toShort())
    font.putShort(selector.toShort())
    font.putShort((tables.size * RECORD_SIZE - searchRange).toShort())
    var offset = directorySize
    var headOffset = 0
    tables.entries.forEachIndexed { index, (tag, bytes) ->
        val record = SFNT_HEADER + index * RECORD_SIZE
        font.position(record)
        font.put(tag.toByteArray(Charsets.ISO_8859_1))
        font.putInt(checksum(bytes))
        font.putInt(offset)
        font.putInt(bytes.size)
        font.position(offset)
        font.put(bytes)
        if (tag == "head") headOffset = offset
        offset += padded(bytes.size)
    }
    font.putInt(headOffset + CHECKSUM_ADJUSTMENT_AT, CHECKSUM_MAGIC - checksum(font.array()))
    return font.array()
}

private fun padded(size: Int): Int = (size + ALIGNMENT - 1) / ALIGNMENT * ALIGNMENT

private fun checksum(bytes: ByteArray): Int {
    val words = ByteBuffer.wrap(bytes.copyOf(padded(bytes.size)))
    var sum = 0
    while (words.hasRemaining()) sum += words.getInt()
    return sum
}
