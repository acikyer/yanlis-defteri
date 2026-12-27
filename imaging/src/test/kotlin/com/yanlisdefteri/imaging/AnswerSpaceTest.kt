package com.yanlisdefteri.imaging

import com.yanlisdefteri.core.edit.EditRecipe
import com.yanlisdefteri.core.edit.NormRect
import com.yanlisdefteri.imaging.ops.toGray
import com.yanlisdefteri.imaging.text.blobs
import org.junit.Assert.assertTrue
import org.junit.Test
import org.opencv.core.Mat
import org.opencv.imgproc.Imgproc
import java.awt.BasicStroke
import java.awt.Color
import java.awt.Graphics2D
import java.awt.Rectangle

private val AREA = Rectangle(90, 150, 1100, 760)
private const val TEXT_X = 200
private const val FIRST_LINE = 220

private fun Graphics2D.stem(size: Int = 30) {
    color = Color.BLACK
    textFont(size)
    drawString("Aşağıdaki problemi dikkatlice okuyunuz ve", TEXT_X, FIRST_LINE)
    drawString("çözümünüzü aşağıdaki boşluğa yazınız.", TEXT_X, FIRST_LINE + 46)
}

private fun answerLines(dotted: Boolean) =
    Question(AREA) {
        stem()
        stroke =
            if (dotted) {
                BasicStroke(4f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND, 10f, floatArrayOf(0.1f, 12f), 0f)
            } else {
                BasicStroke(2f)
            }
        for (i in 1..4) drawLine(TEXT_X, FIRST_LINE + 46 + i * 60, 1100, FIRST_LINE + 46 + i * 60)
    }

private enum class Badge { CIRCLE, SQUARE, FILLED, LARGE }

private fun numbered(
    badge: Badge,
    size: Int,
) = Question(Rectangle(TEXT_X - 35 - size, 150, 935 + size, 250)) {
    stem()
    val top = FIRST_LINE - 14 - size / 2
    stroke = BasicStroke(3f)
    val x = TEXT_X - 20 - size
    when (badge) {
        Badge.CIRCLE -> drawOval(x, top, size, size)
        Badge.SQUARE -> drawRect(x, top, size, size)
        Badge.FILLED -> fillOval(x, top, size, size)
        Badge.LARGE -> Unit
    }
    if (badge == Badge.LARGE) {
        textFont(size)
        drawString("7.", TEXT_X - 70, FIRST_LINE)
    } else {
        color = if (badge == Badge.FILLED) Color.WHITE else Color.BLACK
        textFont(30)
        drawString("7", x + size / 2 - 9, top + size / 2 + 11)
    }
    color = Color.BLACK
    textFont(34)
    drawString("A) 8          B) 9          C) 10         D) 11", TEXT_X, FIRST_LINE + 140)
}

/** Height over width of everything inked. */
private fun inkShape(image: Mat): Double {
    val gray = toGray(image)
    val ink = Mat()
    Imgproc.threshold(gray, ink, 200.0, 255.0, Imgproc.THRESH_BINARY_INV)
    val box = Imgproc.boundingRect(ink)
    gray.release()
    ink.release()
    return box.height.toDouble() / box.width
}

/** What the user's box holds besides running text: room for the answer and the question's number. */
class AnswerSpaceTest {
    private val engine = Engines.engine

    private fun boxOf(question: Question) =
        NormRect(
            question.area.x.toDouble() / BOOK_WIDTH,
            question.area.y.toDouble() / BOOK_HEIGHT,
            question.area.maxX / BOOK_WIDTH,
            question.area.maxY / BOOK_HEIGHT,
        )

    private fun assertWhole(
        question: Question,
        label: String,
        focal: Double? = null,
    ) {
        val page = alone(question)
        val result = engine.process(PhotoInput(page, focal), EditRecipe(crop = boxOf(question))).image
        val share = inkShape(result) / inkShape(page)
        assertTrue("$label shape=$share", share in 0.98..1.02)
        result.release()
    }

    @Test
    fun ruledAnswerLinesUnderTheTextAreKept() = assertWhole(answerLines(false), "ruled")

    @Test
    fun dottedAnswerLinesUnderTheTextAreKept() = assertWhole(answerLines(true), "dotted")

    @Test
    fun ruledAnswerLinesOfAPhotoAreKept() {
        val question = answerLines(false)
        val shot = Shot(angle = 0.0, pitch = 0.0, curl = 0.0)
        val box = photoBox(question.area, shot, BOOK_WIDTH, BOOK_HEIGHT)
        val result = engine.process(PhotoInput(shoot(alone(question), shot), 26.0), EditRecipe(crop = box)).image
        val share = inkShape(result) / inkShape(alone(question))
        assertTrue("shape=$share", share in 0.98..1.02)
        result.release()
    }

    /** A tall roundish mark left of the text is the badge or the large number. */
    private fun hasNumber(result: ProcessedImage): Boolean {
        val gray = toGray(result.image)
        val ink = Mat()
        Imgproc.threshold(gray, ink, 160.0, 255.0, Imgproc.THRESH_BINARY_INV)
        val tall =
            blobs(ink).any {
                it.h >= 1.8 * result.textHeightPx && it.w < 2 * it.h && it.x < 0.15 * ink.cols() && it.y < 0.3 * ink.rows()
            }
        gray.release()
        ink.release()
        return tall
    }

    private fun numberKept(
        question: Question,
        shot: Shot,
        off: Double,
    ): Boolean {
        val b = photoBox(question.area, shot, BOOK_WIDTH, BOOK_HEIGHT)
        val box = NormRect(b.left - off, b.top - off, b.right + off, b.bottom + off)
        val result = engine.process(PhotoInput(shoot(alone(question), shot), 26.0), EditRecipe(crop = box))
        return hasNumber(result).also { result.image.release() }
    }

    @Test
    fun badgesAndLargeNumbersStayWithTheQuestion() {
        val shots = listOf(Shot(angle = 0.0, pitch = 0.0, curl = 0.0), Shot(angle = 3.0, pitch = 7.0, curl = 60.0))
        val cases = Badge.entries.flatMap { badge -> listOf(54, 62, 70).map { badge to it } }
        val missing =
            cases.flatMap { (badge, size) ->
                val question = numbered(badge, size)
                shots.flatMap { shot ->
                    listOf(0.0, 0.01)
                        .filterNot { numberKept(question, shot, it) }
                        .map { "$badge $size angle=${shot.angle} off=$it" }
                }
            }
        assertTrue("$missing", missing.isEmpty())
    }
}
