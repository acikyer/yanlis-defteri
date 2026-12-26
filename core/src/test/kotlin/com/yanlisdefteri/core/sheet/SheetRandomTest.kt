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
            layout = SheetLayout.entries.random(random),
            marginMm = random.nextDouble(5.0, 30.0),
            gapMm = random.nextDouble(8.0, 24.0),
            title = "Yanlışlar".takeIf { random.nextBoolean() },
            date = day("2026-12-25").takeIf { random.nextBoolean() },
            subject = "Din Kültürü ve Ahlak Bilgisi".takeIf { random.nextBoolean() },
            nameField = random.nextBoolean(),
            logo = random.nextBoolean(),
            pageNumbers = random.nextBoolean(),
            captions = random.nextBoolean(),
        )

    private fun RectMm.overlaps(other: RectMm): Boolean =
        x < other.right - EPS && other.x < right - EPS && y < other.bottom - EPS && other.y < bottom - EPS

    @Test
    fun nothingOverlapsOrLeavesThePage() {
        val random = Random(20261226)
        repeat(1500) { run ->
            val questions = questions(random)
            val options = options(random)
            val plan = SheetLayoutEngine.layout(questions, options)
            val label = "run $run"
            assertEquals(label, questions.map { it.id }, plan.placements.map { it.questionId })
            plan.pages.forEach { check(it, options.marginMm, label) }
            plan.placements.forEach { placement ->
                val source = questions.single { it.id == placement.questionId }
                val rect = placement.imageRect
                val ratio = source.pixelHeight.toDouble() / source.pixelWidth
                assertEquals(label, ratio, rect.height / rect.width, 1e-6)
            }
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
