package com.yanlisdefteri.core.sheet

import com.yanlisdefteri.core.day
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SheetLayoutTest {
    /** 20 px harfle 1 px = 0,095 mm: 800 px sütuna (83 mm) sığar. */
    private fun question(
        id: String,
        width: Int = 800,
        height: Int = 400,
        text: Double = 20.0,
        size: QuestionSize = QuestionSize.NORMAL,
        qr: Boolean = false,
        caption: String? = "Kitap, Test 1",
    ) = SheetQuestion(id, width, height, text, 1, size, caption, qr)

    private fun layout(
        vararg questions: SheetQuestion,
        options: SheetOptions = SheetOptions(),
    ) = SheetLayoutEngine.layout(questions.toList(), options)

    private inline fun <reified T : SheetItem> SheetPlan.items(page: Int = 0) = pages[page].items.filterIsInstance<T>()

    @Test
    fun twoColumnsAre89MmWideWithAn8MmGap() {
        val plan = layout(question("a"), question("b"))
        val (a, b) = plan.items<SheetItem.Image>().map { it.rect }
        assertEquals(12.0 + 6.0, a.x, 1e-9)
        assertEquals(12.0 + 89.0 + 8.0 + 6.0, b.x, 1e-9)
        assertEquals(a.y, b.y, 1e-9)
        assertEquals(76.0, a.width, 1e-9)
    }

    @Test
    fun textIsPrintedAtTheTargetHeight() {
        val second = question("b", width = 1200, height = 600, text = 40.0)
        val plan = layout(question("a", width = 700, text = 20.0), second)
        plan.placements.zip(listOf(700 to 20.0, 1200 to 40.0)).forEach { (placement, source) ->
            val printed = source.second * placement.imageRect.width / source.first
            assertEquals(1.9, printed, 1e-9)
        }
    }

    @Test
    fun sizeChoiceScalesText() {
        val widths =
            QuestionSize.entries
                .map { layout(question("a", width = 600, size = it)).placements.single() }
                .map { it.imageRect.width }
        assertEquals(listOf(48.45, 57.0, 68.4), widths.map { Math.round(it * 100) / 100.0 })
    }

    @Test
    fun wideQuestionGetsFullWidthInsteadOfSmallerText() {
        val plan = layout(question("a"), question("wide", width = 1600), question("c"))
        val wide = plan.placements[1]
        assertTrue(wide.fullWidth)
        assertEquals(152.0, wide.imageRect.width, 1e-9)
        assertFalse(SheetWarning.SHRUNK_TO_FIT in wide.warnings)
        val (a, _, c) = plan.placements.map { it.imageRect }
        assertEquals(a.x, c.x, 1e-9)
        assertTrue(wide.imageRect.y > a.y && c.y > wide.imageRect.y)
    }

    @Test
    fun slightlyWideQuestionStaysInItsColumn() {
        val placement = layout(question("a", width = 900)).placements.single()
        assertFalse(placement.fullWidth)
        assertEquals(83.0, placement.imageRect.width, 1e-9)
    }

    @Test
    fun widerThanThePageShrinksWithWarning() {
        val placement = layout(question("a", width = 4000, height = 1000)).placements.single()
        assertEquals(180.0, placement.imageRect.width, 1e-9)
        assertTrue(SheetWarning.SHRUNK_TO_FIT in placement.warnings)
    }

    @Test
    fun tooTallQuestionShrinksToThePage() {
        val plan = layout(question("a", width = 800, height = 8000, qr = true))
        val placement = plan.placements.single()
        assertTrue(SheetWarning.SHRUNK_TO_FIT in placement.warnings)
        assertEquals(1, plan.pages.size)
        assertTrue(
            plan
                .items<SheetItem.Qr>()
                .single()
                .rect.bottom <= 285.0 + 1e-9,
        )
    }

    @Test
    fun tallQuestionNarrowerThanAColumnSharesItsRow() {
        val plan = layout(question("a", width = 1200, height = 12000), question("b"))
        val (tall, other) = plan.placements
        assertFalse(tall.fullWidth)
        assertTrue(SheetWarning.SHRUNK_TO_FIT in tall.warnings)
        assertEquals(tall.imageRect.y, other.imageRect.y, 1e-9)
    }

    @Test
    fun dpiAndItsWarnings() {
        fun warnings(pixels: Int) = layout(question("a", width = pixels, text = pixels / 40.0)).placements.single()
        val sharp = warnings(1000)
        assertEquals(1000 / (76.0 / 25.4), sharp.dpi, 1e-6)
        assertTrue(sharp.warnings.isEmpty())
        assertEquals(setOf(SheetWarning.LOW_DPI), warnings(800).warnings)
        assertEquals(setOf(SheetWarning.LOW_DPI, SheetWarning.VERY_LOW_DPI), warnings(500).warnings)
    }

    @Test
    fun unknownTextHeightFillsTheColumn() {
        val placement = layout(question("a", text = 0.0)).placements.single()
        assertEquals(83.0, placement.imageRect.width, 1e-9)
        val small = layout(question("a", text = Double.NaN, size = QuestionSize.SMALL)).placements.single()
        assertEquals(83.0 * 0.85, small.imageRect.width, 1e-9)
    }

    @Test
    fun qrIs12MmBelowTheImageAndCaptionAtTheBottom() {
        val plan = layout(question("a", qr = true))
        val image = plan.items<SheetItem.Image>().single().rect
        val qr = plan.items<SheetItem.Qr>().single().rect
        val caption = plan.items<SheetItem.Text>().single { it.kind == TextKind.CAPTION }.rect
        assertEquals(12.0, qr.width, 0.0)
        assertEquals(12.0, qr.height, 0.0)
        assertTrue(qr.y - image.bottom >= 2.0 - 1e-9)
        assertEquals(12.0 + 89.0, qr.right, 1e-9)
        assertEquals(qr.bottom, caption.bottom, 1e-9)
        assertTrue(caption.right <= qr.x)
    }

    @Test
    fun captionsAndHeaderPartsCanBeTurnedOff() {
        val plan = layout(question("a"), options = SheetOptions(captions = false))
        assertEquals(listOf(TextKind.QUESTION_NUMBER), plan.items<SheetItem.Text>().map { it.kind })
        assertTrue(plan.items<SheetItem.Line>().isEmpty())
        assertTrue(plan.items<SheetItem.Logo>().isEmpty())
        assertEquals(
            12.0,
            plan
                .items<SheetItem.Image>()
                .single()
                .rect.y,
            1e-9,
        )
    }

    @Test
    fun headerAndPageNumberArePrintedOnEveryPage() {
        val options =
            SheetOptions(
                title = "Matematik yanlışları",
                date = day("2026-12-25"),
                subject = "Matematik",
                nameField = true,
                logo = true,
                pageNumbers = true,
            )
        val plan = SheetLayoutEngine.layout((1..12).map { question("q$it", height = 900) }, options)
        assertTrue(plan.pages.size > 1)
        plan.pages.indices.forEach { page ->
            val texts = plan.items<SheetItem.Text>(page).associate { it.kind to it.text }
            assertEquals("Matematik yanlışları", texts[TextKind.TITLE])
            assertEquals("25.12.2026", texts[TextKind.DATE])
            assertEquals("Matematik", texts[TextKind.SUBJECT])
            assertTrue(texts.getValue(TextKind.NAME_FIELD).startsWith("Ad soyad:"))
            assertEquals("${page + 1} / ${plan.pages.size}", texts[TextKind.PAGE_NUMBER])
            assertEquals(1, plan.items<SheetItem.Logo>(page).size)
        }
    }

    @Test
    fun freeSpaceIsSharedEquallyBetweenRows() {
        val plan = layout(*(1..6).map { question("q$it", qr = true) }.toTypedArray())
        val images = plan.items<SheetItem.Image>().map { it.rect }
        val rows = images.map { it.y }.distinct()
        assertEquals(3, rows.size)
        assertEquals(rows[1] - rows[0], rows[2] - rows[1], 1e-9)
        assertEquals(285.0, plan.items<SheetItem.Qr>().maxOf { it.rect.bottom }, 1e-9)
    }

    @Test
    fun marginAndGapAreAdjustableAndClamped() {
        val wide = layout(question("a"), question("b"), options = SheetOptions(marginMm = 20.0, gapMm = 12.0))
        val (a, b) = wide.items<SheetItem.Image>().map { it.rect }
        assertEquals(26.0, a.x, 1e-9)
        assertEquals((170.0 - 12.0) / 2 + 12.0, b.x - a.x, 1e-9)
        val clamped = layout(question("a"), options = SheetOptions(marginMm = 0.0))
        assertEquals(
            11.0,
            clamped.placements
                .single()
                .imageRect.x,
            1e-9,
        )
    }

    @Test
    fun solutionLayoutDrawsLinesUnderEachFullWidthQuestion() {
        val options = SheetOptions(layout = SheetLayout.SOLUTION_SPACE)
        val plan = layout(question("a"), question("b"), options = options)
        assertTrue(plan.placements.all { it.fullWidth })
        val (a, b) = plan.placements.map { it.imageRect }
        val lines = plan.items<SheetItem.Line>().map { it.rect }
        assertTrue(lines.count { it.y > a.bottom && it.y < b.y } >= 4)
        assertTrue(lines.count { it.y > b.bottom } >= 4)
        assertEquals(18.0, lines.first().x, 1e-9)
        assertEquals(198.0, lines.first().right, 1e-9)
    }

    @Test
    fun cutoutCardsTileInTwoColumns() {
        val options = SheetOptions(layout = SheetLayout.CUTOUT)
        val plan = layout(question("a", width = 600), question("b", width = 600), options = options)
        val (a, b) = plan.items<SheetItem.CutBorder>().map { it.rect }
        assertEquals(93.0, a.width, 1e-9)
        assertEquals(a.right, b.x, 1e-9)
        assertEquals(a.height, b.height, 1e-9)
        val image = plan.items<SheetItem.Image>().first().rect
        assertEquals(a.x + 4.0 + 6.0, image.x, 1e-9)
        assertEquals(a.y + 4.0, image.y, 1e-9)
    }

    @Test
    fun subjectAloneOpensTheHeader() {
        val plan = layout(question("a"), options = SheetOptions(subject = "Fen Bilimleri"))
        val subject = plan.items<SheetItem.Text>().single { it.kind == TextKind.SUBJECT }
        val rule = plan.items<SheetItem.Line>().single()
        assertTrue(subject.rect.bottom <= rule.rect.y)
        assertEquals(
            28.0,
            plan.placements
                .single()
                .imageRect.y,
            1e-9,
        )
    }

    @Test
    fun numberIsBoldAndThreeDigitsWidenTheGutterForAll() {
        fun plan(number: Int) = layout(question("a"), question("b").copy(number = number))
        listOf(99 to 6.0, 100 to 8.0, 999 to 8.0).forEach { (number, gutter) ->
            val plan = plan(number)
            val numbers = plan.items<SheetItem.Text>().filter { it.kind == TextKind.QUESTION_NUMBER }
            val images = plan.items<SheetItem.Image>().map { it.rect }
            numbers.zip(images).forEach { (text, image) ->
                assertTrue(text.bold)
                assertEquals(gutter, text.rect.width, 1e-9)
                assertEquals(text.rect.right, image.x, 1e-9)
            }
        }
    }

    @Test
    fun emptyInputHasNoPages() {
        assertTrue(layout().pages.isEmpty())
    }
}
