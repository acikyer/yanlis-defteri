package com.yanlisdefteri.app.e2e.paper

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTouchInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.yanlisdefteri.app.testing.Covers
import com.yanlisdefteri.app.testing.samples.SampleEntry
import com.yanlisdefteri.app.testing.seed.Seed
import com.yanlisdefteri.app.testing.seed.Seeded
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

private const val MAX_BYTES = 10L * 1024 * 1024

@RunWith(AndroidJUnit4::class)
class PreviewE2eTest : PaperE2eTest() {
    @Test
    @Covers("AKIS-16", "DEF-09")
    fun notebookSelectionReorderedAndResizedBecomesAnA4Pdf() {
        val chosen = app.entries.take(3)
        launchNotebook()
        click("Sık liste")
        chosen.forEach(::select)
        waitText("3 soru seçili")
        click("A4 yap")
        waitText("3 soru seçili")
        waitUntil { rowNames().size == 3 }
        val resized = app.entries.single { name(it) == rowNames().last() }
        val normal = printed().widthOf(resized)
        row("boyutu değiştir", resized).performScrollTo()
        tap("${name(resized)}, boyutu değiştir")
        waitText("Büyük")
        val order = dragFirstRowToEnd().map(::idOf)
        openSettings()
        typeTitle("Hafta sonu tekrarı")
        saveSettings()

        val pdf = printed()

        assertEquals(ids(chosen).toSet(), order.toSet())
        assertTrue(pdf.sizes.isNotEmpty() && pdf.sizes.all { it == 595 to 842 })
        assertEquals(order, pdf.questionIds)
        assertEquals(listOf("1.", "2.", "3."), pdf.numbers)
        assertEquals(3, pdf.images.size)
        assertTrue("${pdf.widthOf(resized)} $normal", pdf.widthOf(resized) > normal)
        assertTrue("Hafta sonu tekrarı" in pdf.texts)
        assertTrue(printedDate in pdf.texts)
        assertTrue(pdf.images.all { it.bottom >= 0 && it.top <= 842 })
    }

    private fun PrintedPdf.widthOf(entry: SampleEntry) = images[questionIds.indexOf(ids(listOf(entry)).single())].width

    private fun dragFirstRowToEnd(): List<String> {
        val before = rowNames()
        val moved = app.entries.single { name(it) == before.first() }
        row("sürükle", moved).performScrollTo().performTouchInput {
            down(center)
            repeat(20) { moveBy(Offset(0f, height * 3f / 20)) }
            up()
        }
        waitUntil { rowNames() != before }
        assertEquals(before.drop(1) + before.first(), rowNames())
        return rowNames()
    }

    @Test
    @Covers("ONI-01")
    fun backFromPreviewKeepsOrderAndSettings() {
        openPaper(app.entries.take(3))
        val order = rowNames()
        scrollClick("Kesilebilir")
        awaitNewPdf { click("Önizle") }

        tap("Geri")

        waitText("Önizle")
        assertEquals(order, rowNames())
        val again = printed()
        assertEquals(order.map(::idOf), again.questionIds)
        assertTrue(again.pages.all { it.dashedLines.isNotEmpty() })
    }

    @Test
    @Covers("ONI-07")
    fun retryPreparesThePreviewAgainOnceTheImageIsReadable() {
        val entry = app.entries.first()
        openPaper(listOf(entry))
        val image = app.data.files.file(stored(entry).imageFile)
        val bytes = image.readBytes()
        image.writeBytes(byteArrayOf(1, 2, 3))
        click("Önizle")
        waitText("Yeniden dene")

        image.writeBytes(bytes)
        val pdf = awaitNewPdf { click("Yeniden dene") }

        assertEquals(ids(listOf(entry)), PrintedPdf(pdf).questionIds)
        absent("Yeniden dene")
    }

    @Test
    @Seeded(Seed.FULL)
    fun twentyQuestionPdfStaysUnderTenMegabytes() {
        val chosen = app.entries.take(20)
        chosen.forEach { enlarge(app.data.files.file(stored(it).imageFile)) }
        openPaper(chosen)

        val pdf = printed()

        assertEquals(ids(chosen), pdf.questionIds)
        assertEquals(20, pdf.images.size)
        assertTrue("${pdf.file.length()}", pdf.file.length() <= MAX_BYTES)
        shown("20 soru seçili")
    }

    // Örnek veri küçüktür; boyut sınırı baskı çözünürlüğündeki görsellerle anlamlıdır.
    private fun enlarge(file: File) = writePhoto(file)
}
