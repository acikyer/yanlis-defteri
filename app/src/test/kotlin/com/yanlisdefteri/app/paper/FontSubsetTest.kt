package com.yanlisdefteri.app.paper

import com.yanlisdefteri.app.paper.export.AssetFontSource
import com.yanlisdefteri.app.paper.pdf.TrueTypeFont
import com.yanlisdefteri.app.paper.pdf.subsetTrueType
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.nio.ByteBuffer

@RunWith(RobolectricTestRunner::class)
class FontSubsetTest {
    private val turkish = "ğĞıİşŞçÇöÖüÜâ"

    private fun tables(font: ByteArray): Map<String, ByteArray> {
        val data = ByteBuffer.wrap(font)
        return List(data.getShort(4).toInt()) { index ->
            val at = 12 + index * 16
            val offset = data.getInt(at + 8)
            String(font, at, 4, Charsets.ISO_8859_1) to font.copyOfRange(offset, offset + data.getInt(at + 12))
        }.toMap()
    }

    private fun glyph(
        tables: Map<String, ByteArray>,
        id: Int,
    ): ByteArray {
        val loca = ByteBuffer.wrap(tables.getValue("loca"))
        return tables.getValue("glyf").copyOfRange(loca.getInt(id * 4), loca.getInt(id * 4 + 4))
    }

    @Test
    fun keepsIdsAndCompositeParts() {
        val source = AssetFontSource(context.assets)
        listOf(source.regular(), source.bold()).forEach { original ->
            val font = TrueTypeFont(original)
            val used = turkish.map { font.glyphId(it.code) }.toSet()
            assertTrue(0 !in used)

            val subset = subsetTrueType(font, used)
            val tables = tables(subset)

            assertTrue(subset.size < original.size / 4)
            used.forEach { id ->
                val kept = glyph(tables, id)
                assertArrayEquals(font.glyph(id), kept.copyOf(font.glyph(id).size))
            }
            // İ bileşik bir gliftir: parçalarının çizimi de dosyada kalmalı.
            val dotted = ByteBuffer.wrap(font.glyph(font.glyphId('İ'.code)))
            assertTrue(dotted.getShort(0) < 0)
            assertTrue(glyph(tables, dotted.getShort(12).toInt()).isNotEmpty())
            assertEquals(0, glyph(tables, font.glyphId('Q'.code)).size)
            // Tüm dosyanın sağlama toplamı TrueType sabitine eşit olmalı.
            val words = ByteBuffer.wrap(subset)
            var sum = 0
            while (words.hasRemaining()) sum += words.getInt()
            assertEquals(0xB1B0AFBA.toInt(), sum)
        }
    }
}
