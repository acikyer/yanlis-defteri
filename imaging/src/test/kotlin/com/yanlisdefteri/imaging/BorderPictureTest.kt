package com.yanlisdefteri.imaging

import com.yanlisdefteri.core.edit.EditRecipe
import com.yanlisdefteri.imaging.enhance.enhance
import com.yanlisdefteri.imaging.ops.bytes
import com.yanlisdefteri.imaging.ops.toGray
import org.junit.Assert.assertTrue
import org.junit.Test
import org.opencv.core.Mat
import org.opencv.core.Size
import org.opencv.imgproc.Imgproc
import java.awt.Color
import java.awt.Graphics2D
import java.awt.Polygon
import kotlin.random.Random

private const val TEXT = 25.0

private fun cleaned(draw: Graphics2D.() -> Unit): Mat {
    checkNotNull(Engines.engine)
    val page =
        canvas(1200, 800) {
            paragraph(SENTENCES.take(3), 110, 80)
            draw()
        }
    Imgproc.GaussianBlur(page, page, Size(0.0, 0.0), 1.0)
    return enhance(page, EditRecipe(), TEXT).image
}

private fun toned(
    image: Mat,
    x: Int,
    y: Int,
    width: Int,
    height: Int,
): Double {
    val part = image.submat(y, y + height, x, x + width).clone()
    val gray = if (part.channels() == 1) part else toGray(part)
    val pixels = gray.bytes()
    return pixels.count { (it.toInt() and 0xff) < 225 }.toDouble() / pixels.size
}

class BorderPictureTest {
    @Test
    fun texturedGrayPhotoAtTheBorderKeepsItsTones() {
        val random = Random(1)
        val out =
            cleaned {
                for (x in 700 until 1200 step 25) {
                    for (y in 400 until 800 step 25) {
                        val tone = 110 + random.nextInt(60)
                        color = Color(tone, tone, tone)
                        fillRect(x, y, 25, 25)
                    }
                }
            }
        val share = toned(out, 750, 450, 400, 300)
        assertTrue("share=$share", share > 0.9)
    }

    @Test
    fun grayTriangleAtTheBorderStaysFilled() {
        val out =
            cleaned {
                color = Color(140, 140, 140)
                fillPolygon(Polygon(intArrayOf(600, 1200, 1200), intArrayOf(750, 750, 280), 3))
            }
        val share = toned(out, 1000, 550, 180, 180)
        assertTrue("share=$share", share > 0.9)
    }
}
