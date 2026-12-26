package com.yanlisdefteri.imaging

import com.yanlisdefteri.core.edit.NormRect
import org.opencv.core.Core
import org.opencv.core.CvType
import org.opencv.core.Mat
import org.opencv.core.Scalar
import org.opencv.imgproc.Imgproc
import java.awt.Rectangle
import java.util.Random
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/** How a synthetic photo is taken: in plane angle, pitch, cylinder curl towards the lens, light, noise. */
data class Shot(
    val width: Int = 1800,
    val height: Int = 1400,
    val angle: Double = 3.0,
    val pitch: Double = 7.0,
    val curl: Double = 60.0,
    val shade: Double = 0.35,
    val noise: Double = 3.0,
    val seed: Long = 7,
)

/** Pinhole camera looking at a page bent like a cylinder; same focal length as the 26 mm the tests pass. */
private class Camera(
    private val shot: Shot,
    private val pageWidth: Int,
    private val pageHeight: Int,
) {
    private val focal = 26.0 / 36 * maxOf(shot.width, shot.height)
    private val roll = shot.angle * PI / 180
    private val tilt = shot.pitch * PI / 180

    private fun toPage(
        x: Double,
        y: Double,
        z: Double,
    ): DoubleArray {
        val rx = x * cos(roll) + y * sin(roll)
        val ry = -x * sin(roll) + y * cos(roll)
        return doubleArrayOf(rx, ry * cos(tilt) + z * sin(tilt), -ry * sin(tilt) + z * cos(tilt))
    }

    /** Page pixel seen at image pixel [x], [y]: intersects the viewing ray with the bent sheet. */
    fun see(
        x: Int,
        y: Int,
        out: DoubleArray,
    ) {
        val ray = toPage((x - shot.width / 2.0) / focal, (y - shot.height / 2.0) / focal, 1.0)
        val eye = toPage(0.0, 0.0, focal)
        var t = eye[2] / ray[2]
        repeat(6) {
            val u = (t * ray[0] - eye[0]) / pageWidth + 0.5
            val lift = -shot.curl * sin(PI * u.coerceIn(0.0, 1.0))
            t = (eye[2] + lift) / ray[2]
        }
        out[0] = t * ray[0] - eye[0] + pageWidth / 2.0
        out[1] = t * ray[1] - eye[1] + pageHeight / 2.0
    }
}

/** Upright photo box of a page rectangle, the way a user would draw it around one question. */
fun photoBox(
    area: Rectangle,
    shot: Shot,
    pageWidth: Int,
    pageHeight: Int,
): NormRect {
    val camera = Camera(shot, pageWidth, pageHeight)
    val seen = DoubleArray(2)
    var box = NormRect(1.0, 1.0, 0.0, 0.0)
    for (y in 0 until shot.height step 4) {
        for (x in 0 until shot.width step 4) {
            camera.see(x, y, seen)
            if (!area.contains(seen[0], seen[1])) continue
            val nx = x.toDouble() / shot.width
            val ny = y.toDouble() / shot.height
            box = NormRect(minOf(box.left, nx), minOf(box.top, ny), maxOf(box.right, nx), maxOf(box.bottom, ny))
        }
    }
    return box
}

fun shoot(
    page: Mat,
    shot: Shot = Shot(),
): Mat {
    val mapX = FloatArray(shot.width * shot.height)
    val mapY = FloatArray(shot.width * shot.height)
    val camera = Camera(shot, page.cols(), page.rows())
    val seen = DoubleArray(2)
    for (y in 0 until shot.height) {
        for (x in 0 until shot.width) {
            camera.see(x, y, seen)
            val at = y * shot.width + x
            mapX[at] = seen[0].toFloat()
            mapY[at] = seen[1].toFloat()
        }
    }
    val xs = Mat(shot.height, shot.width, CvType.CV_32F).apply { put(0, 0, mapX) }
    val ys = Mat(shot.height, shot.width, CvType.CV_32F).apply { put(0, 0, mapY) }
    val out = Mat()
    Imgproc.remap(page, out, xs, ys, Imgproc.INTER_CUBIC, Core.BORDER_CONSTANT, Scalar(245.0, 245.0, 245.0))
    xs.release()
    ys.release()
    light(out, shot)
    return out
}

/** Grey cast, a diagonal shadow and sensor noise. */
private fun light(
    image: Mat,
    shot: Shot,
) {
    val data = ByteArray((image.total() * 3).toInt())
    image.get(0, 0, data)
    val random = Random(shot.seed)
    for (i in data.indices) {
        val x = i / 3 % image.cols()
        val y = i / 3 / image.cols()
        val gain = 0.86 * (1 - shot.shade * (x.toDouble() / image.cols() + y.toDouble() / image.rows()) / 2)
        val value = (data[i].toInt() and 0xff) * gain + random.nextGaussian() * shot.noise
        data[i] = value.toInt().coerceIn(0, 255).toByte()
    }
    image.put(0, 0, data)
    Imgproc.GaussianBlur(image, image, org.opencv.core.Size(0.0, 0.0), 0.6)
}
