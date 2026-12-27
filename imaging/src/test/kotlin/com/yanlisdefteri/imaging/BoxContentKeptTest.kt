package com.yanlisdefteri.imaging

import com.yanlisdefteri.core.edit.EditRecipe
import com.yanlisdefteri.core.edit.NormRect
import com.yanlisdefteri.imaging.ops.toGray
import org.junit.After
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.opencv.core.Mat
import org.opencv.imgproc.Imgproc
import java.awt.BasicStroke
import java.awt.Color
import java.awt.Graphics2D
import java.awt.Rectangle

private const val LEFT_EDGE = 200
private const val BASE = 220
private const val SECOND = BASE + 46

private val FLAT = Shot(angle = 0.0, pitch = 0.0, curl = 0.0)
private val TILTED = Shot()
private val TILTED_BACK = Shot(angle = -5.0, pitch = 4.0, curl = 35.0)

private fun Graphics2D.text(
    line: String,
    x: Int,
    y: Int,
    size: Int = 30,
) {
    color = Color.BLACK
    textFont(size)
    drawString(line, x, y)
}

private fun Graphics2D.stem(top: Int = BASE) {
    text("Aşağıdaki problemi dikkatlice okuyunuz ve", LEFT_EDGE, top)
    text("çözümünüzü aşağıdaki boşluğa yazınız.", LEFT_EDGE, top + 46)
}

private fun Graphics2D.rule(
    y: Int,
    length: Int = 900,
    x: Int = LEFT_EDGE,
) {
    color = Color.BLACK
    stroke = BasicStroke(2f)
    drawLine(x, y, x + length, y)
}

/** Lines under the stem: [first] below the last text line, then every [pitch]. */
private fun ruled(
    first: Int,
    pitch: Int,
    count: Int = 4,
    length: Int = 900,
): Question {
    val last = SECOND + first + pitch * (count - 1)
    return Question(Rectangle(150, 150, 1100, last + 40 - 150)) {
        stem()
        for (i in 0 until count) rule(SECOND + first + i * pitch, length)
    }
}

private val SUM =
    Question(Rectangle(150, 150, 1100, 340)) {
        text("5 + 7 =", LEFT_EDGE, BASE)
        for (i in 1..4) rule(BASE + i * 60)
    }

private val LABELLED_ANSWER =
    Question(Rectangle(150, 150, 1100, 330)) {
        stem()
        text("Cevap:", LEFT_EDGE, 340)
        rule(342, 200, LEFT_EDGE + 110)
        rule(420, 220)
    }

private fun Graphics2D.frame(
    x: Int,
    width: Int,
    height: Int,
) {
    color = Color.BLACK
    stroke = BasicStroke(2f)
    drawRect(x, 360, width, height)
}

/** An empty frame to write the answer in, under two lines of text. */
private fun framed(
    width: Int,
    height: Int,
) = Question(Rectangle(150, 180, 1000, 330)) {
    stem()
    frame(LEFT_EDGE, width, height)
}

private val LABELLED_FRAME =
    Question(Rectangle(150, 180, 1000, 330)) {
        stem()
        text("Cevap:", LEFT_EDGE, 388)
        frame(LEFT_EDGE + 110, 300, 36)
    }

/** One small box per digit of the answer. */
private fun digitBoxes(
    side: Int,
    gap: Int,
) = Question(Rectangle(150, 180, 1000, 330)) {
    stem()
    for (i in 0 until 5) frame(LEFT_EDGE + i * (side + gap), side, side)
}

private enum class Mark { PILL, SQUARE, DISC, DOT }

private fun numbered(
    mark: Mark,
    width: Int,
    height: Int,
    gap: Int,
) = Question(Rectangle(LEFT_EDGE - gap - width - 30, 130, 930 + gap + width, 300)) {
    stem()
    text("A) 8          B) 9          C) 10         D) 11", LEFT_EDGE, BASE + 140)
    val x = LEFT_EDGE - gap - width
    val top = BASE - 12 - height / 2
    when (mark) {
        Mark.PILL -> fillRoundRect(x, top, width, height, height, height)
        Mark.SQUARE -> fillRect(x, top, width, height)
        Mark.DISC, Mark.DOT -> fillOval(x, top, width, height)
    }
    if (mark != Mark.DOT) {
        color = Color.WHITE
        textFont(30)
        drawString("12", x + width / 2 - 19, top + height / 2 + 11)
    }
}

private fun Graphics2D.asked(top: Int) {
    stem(top)
    text("Bir kenarı 12 santimetre olan karenin çevresi kaçtır?", LEFT_EDGE, top + 92)
    text("A) 24        B) 36        C) 48        D) 60", LEFT_EDGE, top + 160)
}

/** A neighbour of one stem line and a row of choices; the box starts just above its choices. */
private fun underNeighbour(blank: Int): Pair<Question, Question> {
    val top = 280 + blank + 22
    val both =
        Question(Rectangle(150, 250, 1000, top + 190 - 250)) {
            text("Aşağıdakilerden kaçı çift sayıdır?", LEFT_EDGE, 220)
            text("A) 1          B) 2          C) 3", LEFT_EDGE, 280)
            asked(top)
        }
    return both to Question(both.area) { asked(top) }
}

/** Height over width of everything inked. */
private fun inkAspect(image: Mat): Double {
    val gray = toGray(image)
    val ink = Mat()
    Imgproc.threshold(gray, ink, 200.0, 255.0, Imgproc.THRESH_BINARY_INV)
    val box = Imgproc.boundingRect(ink)
    gray.release()
    ink.release()
    return box.height.toDouble() / box.width
}

/** Whatever is inside the user's box and not plainly another question's comes out. */
open class BoxContentKeptTest {
    private val engine = Engines.engine

    private fun aspect(
        printed: Question,
        shot: Shot?,
    ): Double {
        val a = printed.area
        val result =
            if (shot == null) {
                val box =
                    NormRect(
                        a.x.toDouble() / BOOK_WIDTH,
                        a.y.toDouble() / BOOK_HEIGHT,
                        a.maxX / BOOK_WIDTH,
                        a.maxY / BOOK_HEIGHT,
                    )
                engine.process(PhotoInput(alone(printed), null), EditRecipe(crop = box))
            } else {
                val box = photoBox(a, shot, BOOK_WIDTH, BOOK_HEIGHT)
                engine.process(PhotoInput(shoot(alone(printed), shot), 26.0), EditRecipe(crop = box))
            }
        return inkAspect(result.image).also { result.image.release() }
    }

    private fun assertWhole(
        cases: List<Pair<String, Question>>,
        shots: List<Shot?> = listOf(null, FLAT, TILTED),
        wanted: (Question) -> Question = { it },
    ) {
        val problems =
            cases.flatMap { (name, question) ->
                val expected = inkAspect(alone(wanted(question)))
                shots.mapNotNull { shot ->
                    val share = aspect(question, shot) / expected
                    // a degree left after flattening makes long lines a little taller; a lost part costs far more
                    val allowed = if (shot == null || shot.angle == 0.0) 0.97..1.03 else 0.94..1.06
                    "$name angle=${shot?.angle} shape=%.3f".format(share).takeIf { share !in allowed }
                }
            }
        assertTrue(problems.joinToString("\n"), problems.isEmpty())
    }

    @Test
    fun longRuledLinesSurviveTheTiltThatIsLeft() =
        assertWhole(
            listOf("near" to ruled(60, 60), "far" to ruled(140, 60), "longer" to ruled(100, 60, length = 1000)),
            listOf(null, FLAT, TILTED, TILTED_BACK),
        )

    @Test
    fun linesFarFromTheTextAreKept() =
        assertWhole(listOf("160" to ruled(160, 170), "230" to ruled(230, 200), "lone" to ruled(330, 60, count = 1)))

    @Test
    fun linesUnderAShortSumAreKept() {
        assertWhole(listOf("5+7" to SUM), listOf(null, FLAT))
        // a sum has too little text to level the page by, so a tilted one comes out taller
        val share = aspect(SUM, TILTED) / inkAspect(alone(SUM))
        assertTrue("tilted shape=$share", share in 0.94..1.25)
    }

    @Test
    fun shortLinesAreKept() =
        assertWhole(
            listOf(
                "180" to ruled(90, 60, length = 180),
                "100" to ruled(90, 60, length = 100),
                "70" to ruled(90, 60, length = 70),
                "260" to ruled(90, 60, length = 260),
                "labelled" to LABELLED_ANSWER,
            ),
        )

    @Test
    fun lowAnswerFramesAreKept() =
        assertWhole(listOf("300x36" to framed(300, 36), "500x36" to framed(500, 36), "labelled" to LABELLED_FRAME))

    @Test
    fun longAnswerFramesAreKept() {
        val cases = listOf("800x36" to framed(800, 36), "900x44" to framed(900, 44))
        assertWhole(cases, listOf(null, FLAT))
        cases.forEach { (name, question) ->
            // the degree left after flattening makes a frame this long taller, as it does a single line
            val share = aspect(question, TILTED) / inkAspect(alone(question))
            assertTrue("$name tilted shape=$share", share in 0.94..1.10)
        }
    }

    @Test
    fun aRowOfSmallAnswerBoxesIsKept() =
        assertWhole(listOf("36 apart" to digitBoxes(36, 12), "44 apart" to digitBoxes(44, 20), "40 joined" to digitBoxes(40, 0)))

    @Test
    fun widePillsBigFiguresAndFarDotsStayWithTheNumber() =
        assertWhole(
            listOf(
                "pill" to numbered(Mark.PILL, 100, 44, 20),
                "wide pill" to numbered(Mark.PILL, 130, 50, 30),
                "square" to numbered(Mark.SQUARE, 90, 90, 25),
                "big square" to numbered(Mark.SQUARE, 120, 120, 25),
                "disc" to numbered(Mark.DISC, 90, 90, 25),
                "far dot" to numbered(Mark.DOT, 60, 60, 60),
                "farther dot" to numbered(Mark.DOT, 60, 60, 100),
                "small dot" to numbered(Mark.DOT, 34, 34, 60),
            ),
        )

    @Test
    fun aNeighboursChoiceRowDoesNotPullTheWholeNeighbourIn() {
        val cases = listOf(100, 120, 170).map { underNeighbour(it) }
        val wanted = cases.associate { (both, asked) -> both to asked }
        assertWhole(cases.mapIndexed { i, case -> "blank $i" to case.first }) { wanted.getValue(it) }
    }
}

/** The same boxes with serif print. */
class SerifBoxContentKeptTest : BoxContentKeptTest() {
    @Before fun printWithSerifs() {
        Face.current = Face.SERIF
    }

    @After fun printWithoutSerifs() {
        Face.current = Face.SANS
    }
}
