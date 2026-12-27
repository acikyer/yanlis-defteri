package com.yanlisdefteri.imaging

import com.yanlisdefteri.core.edit.EditRecipe
import com.yanlisdefteri.core.edit.NormRect
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.opencv.core.Mat

private val SHOTS =
    listOf(
        Shot(angle = 0.0, pitch = 0.0, curl = 0.0),
        Shot(angle = 3.0, pitch = 7.0, curl = 60.0),
        Shot(angle = -5.0, pitch = 4.0, curl = 35.0),
        Shot(angle = 9.0, pitch = 8.0, curl = 20.0, shade = 0.45),
    )

/** How far each edge of the drawn box is off: outwards when positive, as a share of the photo. */
private val SLOPPINESS = listOf(0.0, 0.04, -0.04)

private fun NormRect.off(by: Double) =
    NormRect(
        (left - by).coerceIn(0.0, 1.0),
        (top - by).coerceIn(0.0, 1.0),
        (right + by).coerceIn(0.0, 1.0),
        (bottom + by).coerceIn(0.0, 1.0),
    )

class BlockCropTest {
    private val engine = Engines.engine
    private val page = bookPage()

    private fun cut(
        question: Question,
        shot: Shot,
        off: Double,
        printed: Mat = page,
        reader: OpenCvImagingEngine = engine,
        recipe: (NormRect) -> EditRecipe = { EditRecipe(crop = it) },
    ): ProcessedImage {
        val box = photoBox(question.area, shot, BOOK_WIDTH, BOOK_HEIGHT).off(off)
        return reader.process(PhotoInput(shoot(printed, shot), 26.0), recipe(box))
    }

    // at output size the smallest dots count too; on the page itself they touch letters or fall under the area limit
    private fun mostMarks(question: Question): Int {
        val a = question.area
        val box =
            NormRect(
                a.x.toDouble() / BOOK_WIDTH,
                a.y.toDouble() / BOOK_HEIGHT,
                (a.x + a.width).toDouble() / BOOK_WIDTH,
                (a.y + a.height).toDouble() / BOOK_HEIGHT,
            )
        val output = engine.process(PhotoInput(alone(question), null), EditRecipe(crop = box)).image
        return maxOf(inkCount(alone(question)), inkCount(output))
    }

    // at output size the smallest dots count too; on the page itself they touch letters or fall under the area limit
    private fun mostMarks(question: Question): Int {
        val a = question.area
        val box =
            NormRect(
                a.x.toDouble() / BOOK_WIDTH,
                a.y.toDouble() / BOOK_HEIGHT,
                (a.x + a.width).toDouble() / BOOK_WIDTH,
                (a.y + a.height).toDouble() / BOOK_HEIGHT,
            )
        val output = engine.process(PhotoInput(alone(question), null), EditRecipe(crop = box)).image
        return maxOf(inkCount(alone(question)), inkCount(output))
    }

    /** Letters of the question, no more and no fewer, and nothing of the page around it. */
    private fun check(
        question: Question,
        shot: Shot,
        off: Double,
    ) {
        val result = cut(question, shot, off)
        val expected = inkCount(alone(question))
        val found = inkCount(result.image)
        val label = "${question.area.x},${question.area.y} $shot off=$off"
        val most = mostMarks(question)
        assertTrue("$label expected=$expected..$most found=$found", found >= expected * 0.97 && found <= most * 1.04)
        val salmon = countPixels(result.image) { b, g, r -> r > 180 && r - g > 60 && r - b > 60 && g - b > 10 }
        assertTrue("$label header pixels=$salmon", salmon < 200)
        val wide = result.image.cols() / result.textHeightPx
        assertTrue("$label width in text heights=$wide", wide < 55)
    }

    private fun checkAll(question: Question) {
        for (shot in SHOTS) for (off in SLOPPINESS) check(question, shot, off)
    }

    @Test
    fun firstQuestionComesOutAlone() = checkAll(FIRST_QUESTION)

    @Test
    fun questionWithTableFigureAndLabelComesOutWhole() = checkAll(SECOND_QUESTION)

    @Test
    fun otherColumnGivesItsOwnQuestion() = checkAll(RIGHT_QUESTION)

    @Test
    fun boxSnappedByTheEngineGivesTheSameQuestion() {
        val photo = PhotoInput(shoot(page, SHOTS[1]), 26.0)
        val rough = photoBox(SECOND_QUESTION.area, SHOTS[1], BOOK_WIDTH, BOOK_HEIGHT)
        val result = engine.process(photo, EditRecipe(crop = engine.snapCrop(photo, 0, rough)))
        val expected = inkCount(alone(SECOND_QUESTION))
        val found = inkCount(result.image)
        assertTrue("found=$found of $expected", found in expected * 97 / 100..mostMarks(SECOND_QUESTION) * 104 / 100)
    }

    @Test
    fun withoutPageModelTheSameCleanUpApplies() {
        val shot = SHOTS[2].copy(curl = 0.0, pitch = 0.0)
        val result = cut(FIRST_QUESTION, shot, 0.03) { EditRecipe(crop = it, flatten = false) }
        val expected = inkCount(alone(FIRST_QUESTION))
        val found = inkCount(result.image)
        assertTrue("found=$found of $expected", found >= expected * 0.97 && found <= mostMarks(FIRST_QUESTION) * 1.04)
    }

    @Test
    fun handMadeCropIsAppliedAsItIs() {
        fun upTo(share: Double) = { box: NormRect -> box.copy(bottom = box.top + (box.bottom - box.top) * share) }
        val exact = cut(FIRST_QUESTION, SHOTS[0], 0.0) { EditRecipe(crop = upTo(0.4)(it), cropExact = true) }
        val hinted = cut(FIRST_QUESTION, SHOTS[0], 0.0) { EditRecipe(crop = upTo(0.6)(it)) }
        val whole = inkCount(alone(FIRST_QUESTION))
        assertTrue("exact=${inkCount(exact.image)} of $whole", inkCount(exact.image) < whole * 0.75)
        assertTrue("hinted=${inkCount(hinted.image)} of $whole", inkCount(hinted.image) >= whole * 0.97)
        val box = photoBox(FIRST_QUESTION.area, SHOTS[0], BOOK_WIDTH, BOOK_HEIGHT)
        val asked = (box.bottom - box.top) * 0.4 * SHOTS[0].height / ((box.right - box.left) * SHOTS[0].width)
        assertEquals(asked, exact.image.rows().toDouble() / exact.image.cols(), 0.03)
    }

    @Test
    fun textHeightFollowsThePrintNotTheCrop() {
        for (face in Face.entries) {
            Face.current = face
            // the engine remembers page models, so the second typeface must not fill the shared one
            val reader = if (face == Face.SANS) engine else OpenCvImagingEngine { nu.pattern.OpenCV.loadLocally() }
            try {
                val printed = bookPage()
                val inPagePixels =
                    listOf(FIRST_QUESTION, SECOND_QUESTION, RIGHT_QUESTION).map {
                        val result = cut(it, SHOTS[0], 0.0, printed, reader)
                        result.textHeightPx * inkWidth(alone(it)) / inkWidth(result.image)
                    }
                assertTrue("$face $inPagePixels", inPagePixels.max() / inPagePixels.min() <= 1.1)
            } finally {
                Face.current = Face.SANS
            }
        }
    }
}
