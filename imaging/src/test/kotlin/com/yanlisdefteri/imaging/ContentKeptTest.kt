package com.yanlisdefteri.imaging

import com.yanlisdefteri.core.edit.EditRecipe
import com.yanlisdefteri.core.edit.NormRect
import com.yanlisdefteri.imaging.ops.toGray
import org.junit.After
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.opencv.core.Core
import org.opencv.core.CvType
import org.opencv.core.Mat
import org.opencv.core.Size
import org.opencv.imgproc.Imgproc

private val SHOTS =
    listOf(
        Shot(angle = 0.0, pitch = 0.0, curl = 0.0),
        Shot(angle = 3.0, pitch = 7.0, curl = 60.0),
        Shot(angle = -5.0, pitch = 4.0, curl = 35.0),
    )
private val SLOPPINESS = listOf(0.0, 0.04, -0.04)
private const val COMPARE_WIDTH = 800.0
private const val REACH = 33

/** The inked box of an image, stretched to one common size so that two renderings can be laid over each other. */
private class Ink(
    val aspect: Double,
    val colored: Double,
    val mask: Mat,
) {
    /** Share of this ink that has ink of [other] close by: how much of this is present there. */
    fun foundIn(other: Ink): Double {
        val level = Mat()
        Imgproc.resize(other.mask, level, mask.size(), 0.0, 0.0, Imgproc.INTER_NEAREST)
        Imgproc.dilate(level, level, Mat.ones(REACH, REACH, CvType.CV_8U))
        Core.bitwise_and(level, mask, level)
        val share = Core.countNonZero(level).toDouble() / Core.countNonZero(mask)
        level.release()
        return share
    }
}

private fun inkOf(image: Mat): Ink {
    val gray = toGray(image)
    val ink = Mat()
    Imgproc.threshold(gray, ink, 200.0, 255.0, Imgproc.THRESH_BINARY_INV)
    val box = Imgproc.boundingRect(ink)
    val colored = countPixels(image) { b, g, r -> maxOf(b, g, r) - minOf(b, g, r) > 16 }
    val level = Mat()
    val size = Size(COMPARE_WIDTH, COMPARE_WIDTH * box.height / box.width)
    Imgproc.resize(ink.submat(box), level, size, 0.0, 0.0, Imgproc.INTER_AREA)
    Imgproc.threshold(level, level, 80.0, 255.0, Imgproc.THRESH_BINARY)
    gray.release()
    ink.release()
    val area = box.width.toDouble() * box.height
    return Ink(box.width.toDouble() / box.height, colored / area, level)
}

/** Everything a question prints must come out, whatever the tilt and however rough the box. */
open class ContentKeptTest {
    private val engine = Engines.engine

    private fun check(question: Question) {
        val page = alone(question)
        val wanted = engine.process(PhotoInput(page, null), EditRecipe()).image
        val expected = inkOf(wanted)
        val problems = ArrayList<String>()
        for (shot in SHOTS) {
            for (off in SLOPPINESS) {
                val box = photoBox(question.area, shot, BOOK_WIDTH, BOOK_HEIGHT)
                val rough = NormRect(box.left - off, box.top - off, box.right + off, box.bottom + off)
                val result = engine.process(PhotoInput(shoot(page, shot), 26.0), EditRecipe(crop = rough)).image
                val found = inkOf(result)
                // ink of the clean page missing from the result, and ink in the result the page does not have
                val recall = expected.foundIn(found)
                val precision = found.foundIn(expected)
                val aspect = found.aspect / expected.aspect
                val coloured = found.colored >= expected.colored * 0.7
                val whole = minOf(recall, precision) >= 0.96 && aspect in 0.96..1.04
                if (!whole || !coloured) {
                    problems.add(
                        "angle=${shot.angle} off=$off recall=%.3f precision=%.3f aspect=%.3f colored=%.4f/%.4f".format(
                            recall,
                            precision,
                            aspect,
                            found.colored,
                            expected.colored,
                        ),
                    )
                }
                result.release()
            }
        }
        assertTrue(problems.joinToString("\n"), problems.isEmpty())
    }

    @Test fun geometryWithThinLinesAndLetterLabels() = check(GEOMETRY)

    @Test fun coordinatePlane() = check(COORDINATE_PLANE)

    @Test fun table() = check(TABLE)

    @Test fun colouredGraph() = check(COLOURED_GRAPH)

    @Test fun choicesInTwoColumns() = check(TWO_COLUMN_CHOICES)

    @Test fun choicesThatAreShapes() = check(SHAPE_CHOICES)

    @Test fun longTurkishParagraph() = check(LONG_PARAGRAPH)

    @Test fun framedQuestion() = check(FRAMED)

    @Test fun grayBox() = check(GRAY_BOX)

    @Test fun creamBox() = check(CREAM_BOX)

    @Test fun skyBlueBox() = check(SKY_BOX)

    @Test fun figureBesideTheText() = check(FIGURE_BESIDE_TEXT)

    @Test fun figureLeftOfTheText() = check(FIGURE_LEFT_OF_TEXT)

    @Test fun uprightLinesOfTheQuestion() = check(UPRIGHT_LINES)

    @Test fun dashedSymmetryLine() = check(SYMMETRY_LINE)

    @Test fun dashedRuleUnderTheHeadIsNotPartOfTheQuestion() {
        val box = photoBox(DASHED_HEAD.area, SHOTS[1], BOOK_WIDTH, BOOK_HEIGHT)
        val (headed, plain) =
            listOf(DASHED_HEAD, BELOW_THE_HEAD).map {
                engine.process(PhotoInput(shoot(alone(it), SHOTS[1]), 26.0), EditRecipe(crop = box)).image
            }
        val coral = countPixels(headed) { b, g, r -> r - b > 60 && r - g > 40 }
        assertTrue("coral pixels left: $coral", coral < 100)
        val shape = { image: Mat -> image.rows().toDouble() / image.cols() }
        assertTrue("${shape(headed)} against ${shape(plain)}", shape(headed) / shape(plain) in 0.95..1.05)
        headed.release()
        plain.release()
    }
}

/** The same questions printed with serifs, as most textbooks are. */
class SerifContentKeptTest : ContentKeptTest() {
    @Before fun printWithSerifs() {
        Face.current = Face.SERIF
    }

    @After fun printWithoutSerifs() {
        Face.current = Face.SANS
    }
}
