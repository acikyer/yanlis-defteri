package com.yanlisdefteri.core.sheet

import com.yanlisdefteri.core.day
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class SheetRandomTest {
    private fun questions(random: Random): List<SheetQuestion> {
        val offset = listOf(0, 90, 970).random(random)
        return List(random.nextInt(1, 30)) { index ->
            SheetQuestion(
                id = "q$index",
                pixelWidth = random.nextInt(20, 5000),
                pixelHeight = random.nextInt(20, 7000),
                textHeightPx = if (random.nextInt(8) == 0) 0.0 else random.nextDouble(4.0, 90.0),
                number = index + 1 + offset,
                size = QuestionSize.entries.random(random),
                caption = "Kitap".takeIf { random.nextBoolean() },
                qr = random.nextBoolean(),
            )
        }
    }

    private fun options(random: Random) =
        SheetOptions(
            marginMm = random.nextDouble(5.0, 30.0),
            gapMm = random.nextDouble(8.0, 24.0),
            title = listOf(null, "Yanlışlar", "Çok uzun bir başlık ".repeat(6)).random(random),
            date = day("2026-12-25").takeIf { random.nextBoolean() },
            subject = "Din Kültürü ve Ahlak Bilgisi".takeIf { random.nextBoolean() },
            nameField = random.nextBoolean(),
            logo = random.nextBoolean(),
            pageNumbers = random.nextBoolean(),
            captions = random.nextBoolean(),
        )

    private fun RectMm.overlaps(other: RectMm): Boolean =
        x < other.right - EPS && other.x < right - EPS && y < other.bottom - EPS && other.y < bottom - EPS

    // Çoğu dar sorular: sütun akışı ancak böyle sık denenir.
    private fun narrow(random: Random) =
        questions(random).map {
            val height = random.nextInt(50, 2500)
            if (random.nextInt(5) == 0) it else it.copy(pixelWidth = 600, pixelHeight = height, textHeightPx = 20.0)
        }

    @Test
    fun everyLayoutKeepsOrderAndNeverOverlaps() {
        val random = Random(20261226)
        repeat(600) { run ->
            val questions = if (run % 2 == 0) questions(random) else narrow(random)
            val options = options(random)
            SheetLayout.entries.forEach { layout ->
                val chosen = options.copy(layout = layout)
                verify(questions, chosen, SheetLayoutEngine.layout(questions, chosen), "run $run $layout")
            }
        }
    }

    private fun verify(
        questions: List<SheetQuestion>,
        options: SheetOptions,
        plan: SheetPlan,
        label: String,
    ) {
        val ids = questions.map { it.id }
        assertEquals(label, ids, plan.placements.map { it.questionId })
        val images = plan.pages.flatMap { it.items.filterIsInstance<SheetItem.Image>() }
        assertEquals(label, ids, images.map { it.questionId })
        plan.pages.forEach { check(it, options.marginMm, label) }
        plan.placements.zip(questions).forEach { (placement, source) ->
            val rect = placement.imageRect
            val ratio = source.pixelHeight.toDouble() / source.pixelWidth
            assertEquals(label, ratio, rect.height / rect.width, 1e-6)
        }
        plan.placements.zipWithNext().forEach { (a, b) -> assertTrue(label, readsAfter(a, b)) }
        if (options.layout == SheetLayout.SOLUTION_SPACE) assertWritingSpace(plan, label)
    }

    // Okuma sırası: sonraki soru ya aşağıda ya sağdaki sütunda ya da sonraki sayfadadır.
    private fun readsAfter(
        first: Placement,
        next: Placement,
    ): Boolean =
        next.pageIndex > first.pageIndex ||
            (
                next.pageIndex == first.pageIndex &&
                    (next.imageRect.y >= first.imageRect.bottom - EPS || next.imageRect.x > first.imageRect.x)
            )

    private fun assertWritingSpace(
        plan: SheetPlan,
        label: String,
    ) {
        val needed = (SheetMetrics.MIN_SOLUTION_MM / SheetMetrics.SOLUTION_LINE_SPACING_MM).toInt()
        plan.placements.forEach { placement ->
            val items = plan.pages[placement.pageIndex].items
            val bottom = placement.imageRect.bottom
            val next =
                items
                    .filterIsInstance<SheetItem.Image>()
                    .map { it.rect.y }
                    .filter { it > bottom }
                    .minOrNull() ?: Double.MAX_VALUE
            val lines =
                items.count {
                    it is SheetItem.Line && it.kind == LineKind.SOLUTION && it.rect.y > bottom && it.rect.y < next
                }
            assertTrue("$label $lines", lines >= needed)
        }
    }

    private fun check(
        page: SheetPage,
        margin: Double,
        label: String,
    ) {
        assertTrue(label, page.items.any { it is SheetItem.Image })
        page.items.forEach {
            assertTrue("$label $it", it.rect.x >= margin - EPS && it.rect.y >= margin - EPS)
            assertTrue("$label $it", it.rect.right <= 210 - margin + EPS && it.rect.bottom <= 297 - margin + EPS)
            assertTrue("$label $it", it.rect.width >= 0 && it.rect.height >= 0)
        }
        val solid = page.items.filterNot { it is SheetItem.CutBorder }
        solid.forEachIndexed { index, first ->
            solid.drop(index + 1).forEach { second ->
                assertTrue("$label $first / $second", !first.rect.overlaps(second.rect))
            }
        }
        val cards = page.items.filterIsInstance<SheetItem.CutBorder>().map { it.rect }
        cards.forEachIndexed { index, first ->
            assertTrue(label, cards.drop(index + 1).none { first.overlaps(it) })
        }
        cards.forEach { card ->
            val crossing = solid.filter { it.rect.overlaps(card) }
            assertTrue(label, crossing.all { it.rect.x >= card.x && it.rect.right <= card.right + EPS })
            assertTrue(label, crossing.all { it.rect.y >= card.y && it.rect.bottom <= card.bottom + EPS })
        }
    }

    private companion object {
        const val EPS = 1e-6
    }
}
