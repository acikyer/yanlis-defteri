package com.yanlisdefteri.app.e2e.paper

import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTouchInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.yanlisdefteri.app.testing.Covers
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

private val layouts = listOf("İki sütun", "Çözüm boşluklu", "Kesilebilir")

@RunWith(AndroidJUnit4::class)
@Suppress("TooManyFunctions")
class A4PaperE2eTest : PaperE2eTest() {
    private fun chooseLayout(name: String): PrintedPdf {
        scrollClick(name)
        waitUntil { exists(hasText(name) and androidx.compose.ui.test.isSelected()) }
        layouts.forEach {
            val node = compose.onNodeWithText(it)
            if (it == name) node.assertIsSelected() else node.assertIsNotSelected()
        }
        return printed()
    }

    private fun PrintedPdf.columns() = images.map { it.left.toInt() }.toSet().size

    private fun PrintedPdf.assertWholeQuestions() {
        assertEquals(app.entries.size, images.size)
        pages.forEachIndexed { page, printed ->
            val (width, height) = sizes[page]
            printed.images.forEach { assertTrue("$it", it.left >= 0 && it.bottom >= 0 && it.right <= width && it.top <= height) }
            printed.images.forEachIndexed { index, one ->
                printed.images.drop(index + 1).forEach { other ->
                    val apart =
                        one.right <= other.left || other.right <= one.left || one.top <= other.bottom || other.top <= one.bottom
                    assertTrue("Sorular üst üste: $one $other", apart)
                }
            }
        }
    }

    @Test
    @Covers("KAG-01")
    fun headerButtonOpensPaperSettings() {
        openPaper()

        openSettings()

        shown("Kâğıt ayarları")
        shown("Sorular arası boşluk")
        absent("Önizle")
    }

    @Test
    @Covers("KAG-02", "KAG-03", "KAG-04", "AKIS-17")
    fun everyLayoutPrintsByItsOwnRulesWithAndWithoutCodes() {
        openPaper()
        val order = rowNames().map(::idOf)

        listOf(true, false).forEach { codes ->
            if (!codes) scrollClick("Karekod ekle")
            val columns = chooseLayout("İki sütun")
            val spaced = chooseLayout("Çözüm boşluklu")
            val cut = chooseLayout("Kesilebilir")

            listOf(columns, spaced, cut).forEach { pdf ->
                pdf.assertWholeQuestions()
                assertTrue(pdf.sizes.all { it == 595 to 842 })
                assertEquals(List(order.size) { "${it + 1}." }, pdf.numbers)
                assertEquals(if (codes) order else emptyList(), pdf.questionIds)
            }
            assertEquals("İki sütun", 2, columns.columns())
            assertTrue("İki sütunda kesme çizgisi", columns.pages.all { it.dashedLines.isEmpty() })
            assertTrue("Çözüm boşluklunun kesme çizgisi", spaced.pages.all { it.dashedLines.isEmpty() })
            spaced.pages.forEach { page ->
                page.images.forEach { image ->
                    val below = page.solidLines.count { it.width > image.width / 2 && it.top < image.bottom }
                    assertTrue("Sorunun altında çözüm alanı yok", below > 0)
                }
            }
            assertTrue("Kesme çizgisi basılmadı", cut.pages.all { it.dashedLines.isNotEmpty() })
        }
    }

    @Test
    @Covers("KAG-05")
    fun addQuestionGoesToTheNotebookAndAppendsTheSelection() {
        val first = app.entries.first()
        val added = app.entries.last()
        openPaper(listOf(first))

        click("Soru ekle")
        waitText("${app.entries.size} soru")
        bottomTab("Defter").assertIsSelected()
        click("Sık liste")
        select(added)
        waitText("1 soru seçili")
        click("A4 yap")

        waitText("2 soru seçili")
        waitUntil { rowNames().size == 2 }
        assertEquals(listOf(name(first), name(added)), rowNames())
        assertEquals(ids(listOf(first, added)), printed().questionIds)
    }

    @Test
    @Covers("KAG-06")
    fun sizeButtonStepsThroughTheSizesAndThePrintFollows() {
        val entry = app.entries.first()
        openPaper(listOf(entry))
        val normal = printed().images.single()

        val widths =
            listOf("Büyük", "Küçük", "Normal").associateWith { size ->
                row("boyutu değiştir", entry).performScrollTo()
                tap("${name(entry)}, boyutu değiştir")
                waitText(size)
                printed().images.single().width
            }

        assertTrue("$widths ${normal.width}", widths.getValue("Büyük") > normal.width)
        assertTrue("$widths ${normal.width}", widths.getValue("Küçük") < normal.width)
        assertEquals(normal.width, widths.getValue("Normal"), 0.01f)
    }

    @Test
    @Covers("KAG-07")
    fun draggingTheHandleReordersRowsNumbersAndPrint() {
        openPaper(app.entries.take(3))
        val before = rowNames()
        val moved = app.entries.single { name(it) == before.first() }

        row("sürükle", moved).performScrollTo().performTouchInput {
            down(center)
            repeat(20) { moveBy(androidx.compose.ui.geometry.Offset(0f, height * 3f / 20)) }
            up()
        }

        waitUntil { rowNames() != before }
        val after = rowNames()
        assertEquals(before.drop(1) + before.first(), after)
        val pdf = printed()
        assertEquals(after.map(::idOf), pdf.questionIds)
        assertEquals(listOf("1.", "2.", "3."), pdf.numbers)
    }

    @Test
    @Covers("KAG-08")
    fun removedQuestionLeavesThePaperButStaysInTheNotebook() {
        val entries = app.entries.take(3)
        openPaper(entries)

        row("çıkar", entries[1]).performScrollTo()
        tap("${name(entries[1])}, çıkar")

        waitText("2 soru seçili")
        assertEquals(ids(listOf(entries[0], entries[2])), printed().questionIds)
        tab("Defter")
        waitText("${app.entries.size} soru")
        assertEquals("SAVED", stored(entries[1]).status.name)
    }

    @Test
    @Covers("KAG-09")
    fun qrChoiceIsPrintedAndSurvivesRelaunch() {
        val entries = app.entries.take(2)
        openPaper(entries)
        assertEquals(ids(entries), printed().questionIds)

        scrollClick("Karekod ekle")
        assertEquals(emptyList<String>(), printed().questionIds)
        reopenPaper(2)
        assertEquals(emptyList<String>(), printed().questionIds)

        scrollClick("Karekod ekle")
        assertEquals(ids(entries), printed().questionIds)
    }

    @Test
    @Covers("KAG-10")
    fun previewIsDisabledWithoutQuestionsAndOpensWithThem() {
        val entry = app.entries.first()
        openPaper(listOf(entry))
        compose.onNodeWithText("Önizle").assertIsEnabled()

        tap("${name(entry)}, çıkar")
        waitText("Kâğıtta soru yok")
        compose.onNodeWithText("Önizle").assertIsNotEnabled()

        openPaper(listOf(entry))
        awaitNewPdf { click("Önizle") }
        shown("Önizleme")
    }
}
