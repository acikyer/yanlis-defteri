package com.yanlisdefteri.app.catalog

import com.yanlisdefteri.app.testing.catalog.CatalogFiles
import com.yanlisdefteri.app.testing.catalog.CatalogRow
import com.yanlisdefteri.app.testing.catalog.LabelMatcher
import com.yanlisdefteri.app.testing.catalog.LabelTemplate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class LabelMatcherTest {
    private fun rows(vararg labels: String) = labels.mapIndexed { index, label -> CatalogRow("B", "AB-$index", label, "x") }

    @Test
    fun placeholderNeedsAtLeastOneCharacter() {
        val template = LabelTemplate("{araç} ayarı")

        assertTrue(template.matches("Gölge ayarı"))
        assertFalse(template.matches(" ayarı"))
        assertFalse(template.matches("Gölge ayarı kapalı"))
    }

    @Test
    fun numberPlaceholderAcceptsOnlyDigits() {
        val template = LabelTemplate("{n} fotoğrafı işle")

        assertTrue(template.matches("12 fotoğrafı işle"))
        assertFalse(template.matches("Bu fotoğrafı işle"))
    }

    @Test
    fun regexCharactersInLabelAreLiteral() {
        val template = LabelTemplate("{n}. soru (yeni)")

        assertTrue(template.matches("3. soru (yeni)"))
        assertFalse(template.matches("3x soru (yeni)"))
    }

    @Test
    fun mostSpecificRowWins() {
        val matcher = LabelMatcher(rows("{soru}", "{soru} seç", "Geri"), mapOf("soru" to setOf("Merdiven", "Merdiven seç")))

        assertEquals("{soru} seç", matcher.match("Merdiven seç")?.label)
        assertEquals("{soru}", matcher.match("Merdiven")?.label)
        assertEquals("Geri", matcher.match("Geri")?.label)
        assertNull(matcher.match("Bilinmeyen"))
    }

    @Test
    fun purePlaceholderWithoutValuesIsRejected() {
        assertThrows(IllegalArgumentException::class.java) { LabelMatcher(rows("{ders}")) }
        assertThrows(IllegalArgumentException::class.java) { LabelMatcher(rows("{ders} {n}")) }
    }

    @Test
    fun everyPlaceholderExceptNumberNeedsValues() {
        assertThrows(IllegalArgumentException::class.java) { LabelMatcher(rows("{konu} konusunda {n}. yanlış")) }
        LabelMatcher(rows("{n} soru hazır"))
    }

    @Test
    fun fragmentMatchesOnlyOptedInRows() {
        val matcher = LabelMatcher(rows("Say"))
        val labels = listOf("Say, alt yazı", "Say", "alt yazı")

        assertNull(matcher.bestOf(labels))
        assertEquals("AB-0", matcher.bestOf(labels, setOf("AB-0"))?.code)
    }

    @Test
    fun allowedValuesKeepUnknownLabelsOut() {
        val matcher = LabelMatcher(rows("{ders}", "{ders} {n}"), mapOf("ders" to setOf("Fen", "Fen Bilimleri")))

        assertEquals("{ders}", matcher.match("Fen Bilimleri")?.label)
        assertEquals("{ders} {n}", matcher.match("Fen 4")?.label)
        assertNull(matcher.match("Sil"))
    }

    @Test
    fun unseenListsRowsNoElementMatched() {
        val all = rows("Geri", "Paylaş")

        assertEquals(listOf(all[1]), LabelMatcher(all).unseen(listOf(all[0])))
    }

    @Test
    fun everyRealCatalogRowMatchesAnExampleOfItself() {
        val buttons = CatalogFiles.buttons()
        val placeholder = Regex("\\{([^{}]+)\\}")
        val names = buttons.flatMap { row -> placeholder.findAll(row.label).map { it.groupValues[1] } }
        val values = names.associateWith { setOf("x-$it") }

        buttons.groupBy { it.section }.forEach { (_, section) ->
            val matcher = LabelMatcher(section, values - "n")
            section.forEach { row ->
                val example = placeholder.replace(row.label) { if (it.groupValues[1] == "n") "7" else "x-${it.groupValues[1]}" }
                assertEquals(row.label, matcher.match(example)?.label)
            }
        }
    }
}
