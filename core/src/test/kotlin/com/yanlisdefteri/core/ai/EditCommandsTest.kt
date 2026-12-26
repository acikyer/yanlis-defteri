package com.yanlisdefteri.core.ai

import com.yanlisdefteri.core.curriculum.CurriculumParser
import com.yanlisdefteri.core.edit.EditRecipe
import com.yanlisdefteri.core.edit.NormPoint
import com.yanlisdefteri.core.edit.NormRect
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class EditCommandsTest {
    private val parser = AnalysisParser(CurriculumParser.bundled())
    private val page = "[[100,100],[900,120],[950,900],[50,880]]"

    private fun analysis(commands: String) =
        requireNotNull(parser.analysis("""{"sorular":[{"kutu":[100,200,300,900]}],"komutlar":{$commands}}"""))

    private fun assertBox(
        expected: List<Double>,
        box: NormRect?,
    ) {
        val actual = requireNotNull(box)
        val edges = listOf(actual.left, actual.top, actual.right, actual.bottom)
        expected.zip(edges).forEach { (want, got) -> assertEquals(want, got, EPS) }
    }

    private fun assertPoints(
        expected: List<Pair<Double, Double>>,
        points: List<NormPoint>?,
    ) {
        val actual = requireNotNull(points)
        assertEquals(expected.size, actual.size)
        expected.zip(actual).forEach { (want, got) ->
            assertEquals(want.first, got.x, EPS)
            assertEquals(want.second, got.y, EPS)
        }
    }

    @Test
    fun boxesFollowTheQuarterTurn() {
        fun box(degrees: Int) = analysis(""""dondur":$degrees""").questions.single().box
        assertBox(listOf(0.1, 0.2, 0.3, 0.9), box(0))
        assertBox(listOf(0.1, 0.1, 0.8, 0.3), box(90))
        assertBox(listOf(0.7, 0.1, 0.9, 0.8), box(180))
        assertBox(listOf(0.2, 0.7, 0.9, 0.9), box(-90))
        assertBox(listOf(0.2, 0.7, 0.9, 0.9), box(270 - 360))
    }

    @Test
    fun cornersTurnAndStartAtTheNewTopLeft() {
        fun corners(degrees: Int) = analysis(""""dondur":$degrees,"koseler":$page""").commands.corners
        assertPoints(listOf(0.12 to 0.05, 0.9 to 0.1, 0.88 to 0.9, 0.1 to 0.95), corners(90))
        assertPoints(listOf(0.05 to 0.1, 0.95 to 0.12, 0.9 to 0.9, 0.1 to 0.88), corners(180))
        assertPoints(listOf(0.12 to 0.1, 0.9 to 0.05, 0.88 to 0.95, 0.1 to 0.9), corners(-90))
    }

    @Test
    fun missingOrBrokenCommandsKeepTheStandardCorrection() {
        val standard = EditRecipe()
        val broken = """"dondur":"sol","golge":"çok","kontrast":null,"netlik":{}"""
        listOf("", broken).forEach {
            val commands = analysis(it).commands
            assertEquals(EditCommands(), commands)
            assertEquals(standard, commands.applyTo(standard))
        }
        val tuned = EditRecipe(quarterTurns = 1, shadow = 80, contrast = 60, sharpness = 40)
        assertEquals(tuned, EditCommands().applyTo(tuned))
    }

    @Test
    fun levelWordsStartAtTheEngineStandard() {
        fun levels(word: String) =
            analysis(""""golge":"$word","kontrast":"$word","netlik":"$word"""")
                .commands
                .let { listOf(it.shadow, it.contrast, it.sharpness) }
        assertEquals(listOf(70, 50, 50), levels("yok"))
        assertEquals(listOf(80, 65, 65), levels("hafif"))
        assertEquals(listOf(90, 80, 80), levels("orta"))
        assertEquals(listOf(100, 95, 95), levels("GÜÇLÜ"))
    }

    @Test
    fun firstAnalysisAppliesQuarterTurnsOnly() {
        val applied = EditCommands(quarterTurns = 1, fineRotation = 4.0, shadow = 80).applyTo(EditRecipe())
        assertEquals(EditRecipe(quarterTurns = 1, shadow = 80), applied)
    }

    @Test
    fun pageCornersAreWrittenOnlyWithoutACrop() {
        val result = analysis(""""dondur":90,"koseler":$page""")
        val box = result.questions.single().box
        val whole = result.commands.applyTo(EditRecipe())
        assertEquals(result.commands.corners, whole.corners)
        assertNull(whole.crop)
        val cropped = result.commands.applyTo(EditRecipe(), box)
        assertNull(cropped.corners)
        assertEquals(box, cropped.crop)
        assertNull(result.commands.applyTo(cropped).corners)
        assertNull(result.commands.applyTo(whole, box).corners)
    }

    @Test
    fun existingCropTurnsWithTheRecipeAndHandCropWins() {
        val rough = EditRecipe(crop = NormRect(0.1, 0.2, 0.3, 0.9))
        assertBox(listOf(0.1, 0.1, 0.8, 0.3), EditCommands(quarterTurns = 1).applyTo(rough).crop)
        val hand = rough.copy(cropExact = true)
        val other = NormRect(0.0, 0.0, 0.5, 0.5)
        assertEquals(hand, EditCommands(quarterTurns = 0).applyTo(hand, other))
    }

    @Test
    fun boxWithoutARotationCommandIsTurnedToTheRecipe() {
        val result = analysis("")
        val applied = result.commands.applyTo(EditRecipe(quarterTurns = 1), result.questions.single().box)
        assertEquals(1, applied.quarterTurns)
        assertBox(listOf(0.1, 0.1, 0.8, 0.3), applied.crop)
    }

    @Test
    fun secondLookAddsOntoTheRecipe() {
        val recipe =
            EditRecipe(
                quarterTurns = 3,
                fineRotation = 1.0,
                crop = NormRect(0.1, 0.2, 0.3, 0.9),
                shadow = 95,
                contrast = 80,
                sharpness = 65,
            )
        val content = """{"tamam":false,"komutlar":{"dondur":92,"golge":"orta","netlik":"yok","koseler":$page}}"""
        val refined = requireNotNull(parser.check(content)).commands.refine(recipe)
        assertEquals(0, refined.quarterTurns)
        assertEquals("yan dönüşte ince açı sıfırlanır", 0.0, refined.fineRotation, EPS)
        assertBox(listOf(0.1, 0.1, 0.8, 0.3), refined.crop)
        assertNull(refined.corners)
        assertEquals(listOf(100, 80, 65), listOf(refined.shadow, refined.contrast, refined.sharpness))
        assertEquals(recipe, EditCommands().refine(recipe))
    }

    @Test
    fun fineTiltAddsUpOnlyWithoutASideTurn() {
        val recipe = EditRecipe(fineRotation = 1.0)

        fun refined(command: String) =
            requireNotNull(parser.check("""{"tamam":false,"komutlar":{$command}}""")).commands.refine(recipe)
        assertEquals(3.0, refined(""""dondur":2""").fineRotation, EPS)
        assertEquals(-1.0, refined(""""dondur":178""").fineRotation, EPS)
        assertEquals(0.0, refined(""""dondur":-88""").fineRotation, EPS)
        assertEquals(0.0, EditCommands(quarterTurns = -1, fineRotation = 5.0).refine(recipe).fineRotation, EPS)
    }

    @Test
    fun secondLookClipsLevelsAndTilt() {
        val low = EditRecipe(shadow = 0, fineRotation = 44.0)
        val refined = EditCommands(fineRotation = 5.0, shadow = 70, contrast = 100).refine(low.copy(contrast = 90))
        assertEquals(45.0, refined.fineRotation, EPS)
        assertEquals(0, refined.shadow)
        assertEquals(100, refined.contrast)
    }

    private companion object {
        const val EPS = 1e-9
    }
}
