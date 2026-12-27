// Sayılar görüntü işleme eşikleridir; kullanıldıkları hesabın yanında okunur.
@file:Suppress("MagicNumber")

package com.yanlisdefteri.imaging.enhance

import com.yanlisdefteri.imaging.ops.Mats
import com.yanlisdefteri.imaging.ops.blurred
import com.yanlisdefteri.imaging.ops.bytes
import com.yanlisdefteri.imaging.ops.matOfBytes
import com.yanlisdefteri.imaging.ops.percentile
import com.yanlisdefteri.imaging.ops.resized
import com.yanlisdefteri.imaging.ops.toGray
import com.yanlisdefteri.imaging.ops.withMats
import org.opencv.core.Core
import org.opencv.core.CvType
import org.opencv.core.Mat
import org.opencv.core.Size
import org.opencv.imgproc.Imgproc
import kotlin.math.pow

/** Byte value that paper takes in a normalized image; leaves head room up to 1.27x. */
const val NORM = 200

class ToneSettings(
    val shadow: Int,
    val contrast: Int,
    val sharpness: Int,
) {
    val flattening = (shadow.coerceIn(0, 100) / 70f).coerceAtMost(1f)
    private val extra = ((shadow.coerceIn(0, 100) - 70) / 30f).coerceAtLeast(0f)
    private val bend = (contrast.coerceIn(0, 100) - 50) / 50f
    val white = 0.80f - 0.07f * bend - 0.05f * extra
    val black = 0.30f + 0.10f * bend
    val amount = 0.9f * sharpness.coerceIn(0, 100) / 50f
}

/** Divides by the paper colour; [settings] decides how much of the local shading is removed. */
fun normalize(
    bgr: Mat,
    background: Mat,
    settings: ToneSettings,
): Mat {
    val source = bgr.bytes()
    val paper = background.bytes()
    val global = percentile(paper, 0.5).toFloat()
    val alpha = settings.flattening
    val table =
        ByteArray(256 * 256) {
            val level = global + ((it shr 8) - global) * alpha
            ((it and 0xff) * NORM / maxOf(level, 20f)).toInt().coerceAtMost(255).toByte()
        }
    for (i in source.indices) {
        source[i] = table[(paper[i].toInt() and 0xff shl 8) or (source[i].toInt() and 0xff)]
    }
    return matOfBytes(bgr.rows(), bgr.cols(), 3, source)
}

/** Darkest tone around each pixel, so faint strokes get a lower black point. */
private fun localMinimum(
    gray: Mat,
    scale: Double,
): Mat =
    withMats { m ->
        val soft = m.track(blurred(gray, 1.5 * scale))
        val quarter = m.track(resized(soft, 0.25))
        val size = maxOf(3, Math.round(7 * scale).toInt())
        Imgproc.erode(quarter, quarter, m.track(Mat.ones(size, size, CvType.CV_8U)))
        val smooth = m.track(blurred(quarter, maxOf(1.0, 2.5 * scale)))
        val out = Mat()
        Imgproc.resize(smooth, out, gray.size())
        out
    }

private const val CRISP = 0.5
private const val BLURRED = 0.35

/** 0 for crisp print, 1 for a blurred photo: how much of the ink to paper step the steepest edges make in one pixel. */
private fun blurOf(
    gray: Mat,
    m: Mats,
): Double {
    val dx = m.mat()
    val dy = m.mat()
    Imgproc.Sobel(gray, dx, CvType.CV_16S, 1, 0)
    Imgproc.Sobel(gray, dy, CvType.CV_16S, 0, 1)
    Core.convertScaleAbs(dx, dx, 0.25)
    Core.convertScaleAbs(dy, dy, 0.25)
    Core.max(dx, dy, dx)
    val step = maxOf(1, NORM - percentile(gray.bytes(), 0.02))
    val acuity = percentile(dx.bytes(), 0.99).toDouble() / step
    return ((CRISP - acuity) / (CRISP - BLURRED)).coerceIn(0.0, 1.0)
}

private class Levels(
    val gray: ByteArray,
    val soft: ByteArray,
    val low: ByteArray,
    val settings: ToneSettings,
    // extra sharpening, which brings back the dots and accents a blurred photo has nearly lost
    val boost: Float,
) {
    fun text(i: Int): Float {
        val g = (gray[i].toInt() and 0xff).toFloat() / NORM
        val sharp = g + settings.amount * boost * (g - (soft[i].toInt() and 0xff).toFloat() / NORM)
        val local = (low[i].toInt() and 0xff).toFloat() / NORM + 0.02f
        val black = local.coerceIn(settings.black - 0.06f, 0.66f)
        val t = ((sharp - black) / (settings.white + 0.02f - black)).coerceIn(0f, 1f)
        return if (t > 0.97f) 1f else t
    }
}

private val FIGURE_CURVE = FloatArray(1024) { (((it / 1023f * 1.3f - 0.10f) / 0.87f).coerceIn(0f, 1f)).pow(0.92f) }

private fun figurePixel(
    n: ByteArray,
    soft: ByteArray,
    i: Int,
    out: FloatArray,
) {
    var mean = 0f
    for (c in 0 until 3) {
        val v = (n[3 * i + c].toInt() and 0xff).toFloat() / NORM
        out[c] = v + 0.5f * (v - (soft[3 * i + c].toInt() and 0xff).toFloat() / NORM)
        mean += out[c] / 3
    }
    for (c in 0 until 3) {
        val boosted = mean + (out[c] - mean) * 1.18f
        out[c] = FIGURE_CURVE[(boosted / 1.3f * 1023).toInt().coerceIn(0, 1023)]
    }
}

private fun textPixel(
    n: ByteArray,
    gray: ByteArray,
    t: Float,
    i: Int,
    out: FloatArray,
) {
    val b = n[3 * i].toInt() and 0xff
    val g = n[3 * i + 1].toInt() and 0xff
    val r = n[3 * i + 2].toInt() and 0xff
    val max = maxOf(b, g, r)
    val keep = (((max - minOf(b, g, r)) / (max + 1f) - 0.22f) / 0.15f).coerceIn(0f, 1f)
    if (keep == 0f || t >= 1f) {
        out.fill(t)
        return
    }
    val base = maxOf((gray[i].toInt() and 0xff).toFloat(), 0.05f * NORM)
    for (c in 0 until 3) {
        val ratio = (n[3 * i + c].toInt() and 0xff) / base
        out[c] = (t * (1 + (ratio - 1) * keep)).coerceIn(0f, 1f)
    }
    // vivid ink would otherwise turn black, while the faint fringe of black print must stay black
    val vivid = keep * ((max - minOf(b, g, r) - 50) / 40f).coerceIn(0f, 1f)
    for (c in 0 until 3) {
        val own = (n[3 * i + c].toInt() and 0xff).toFloat() / NORM
        out[c] = maxOf(out[c], vivid * own.coerceAtMost(1f) * 0.9f)
    }
}

/** Smooths picture regions only; [mask] is the figure mask. */
private fun denoiseFigures(
    normalized: Mat,
    mask: Mat,
): Mat {
    val out = normalized.clone()
    val box = Imgproc.boundingRect(mask)
    if (box.width == 0 || box.height == 0) return out
    val view = normalized.submat(box)
    val target = out.submat(box)
    Imgproc.bilateralFilter(view, target, 5, 0.12 * NORM, 3.0)
    view.release()
    target.release()
    return out
}

private class Layers(
    val normalized: ByteArray,
    val clean: ByteArray,
    val soft: ByteArray,
    val alpha: ByteArray,
    val levels: Levels,
)

private fun writePixel(
    out: ByteArray,
    i: Int,
    text: FloatArray,
    picture: FloatArray,
    alpha: Float,
) {
    var darkest = 255
    for (c in 0 until 3) {
        val v = if (alpha >= 1f) picture[c] else text[c] + if (alpha > 0f) alpha * (picture[c] - text[c]) else 0f
        val level = (v.coerceIn(0f, 1f) * 255 + 0.5f).toInt()
        out[3 * i + c] = level.toByte()
        darkest = minOf(darkest, level)
    }
    if (darkest >= 244) for (c in 0 until 3) out[3 * i + c] = -1
}

private fun blend(layers: Layers): ByteArray {
    val out = ByteArray(layers.normalized.size)
    out.fill(-1)
    val text = FloatArray(3)
    val picture = FloatArray(3)
    for (i in layers.alpha.indices) {
        val a = (layers.alpha[i].toInt() and 0xff) / 255f
        val t = if (a < 1f) layers.levels.text(i) else 1f
        if (a == 0f && t >= 1f) continue
        if (a < 1f) textPixel(layers.normalized, layers.levels.gray, t, i, text)
        if (a > 0f) figurePixel(layers.clean, layers.soft, i, picture)
        writePixel(out, i, text, picture, a)
    }
    return out
}

/** Text levels and picture tone curve blended by the figure mask; caller owns the BGR result. */
fun applyTone(
    normalized: Mat,
    figures: Mat,
    settings: ToneSettings,
    scale: Double,
): Mat =
    withMats { m ->
        val gray = m.track(toGray(normalized))
        val blur = blurOf(gray, m)
        val soft = m.track(blurred(gray, (2.2 + 1.3 * blur) * scale))
        val low = m.track(localMinimum(gray, scale))
        val levels = Levels(gray.bytes(), soft.bytes(), low.bytes(), settings, (1 + blur).toFloat())
        val denoised = m.track(denoiseFigures(normalized, figures))
        val wide = m.track(blurred(denoised, maxOf(0.8, 2 * scale)))
        val feather = m.mat()
        Imgproc.dilate(figures, feather, m.track(Mat.ones(5, 5, CvType.CV_8U)))
        Imgproc.GaussianBlur(feather, feather, Size(0.0, 0.0), 2.0)
        val layers = Layers(normalized.bytes(), denoised.bytes(), wide.bytes(), feather.bytes(), levels)
        matOfBytes(normalized.rows(), normalized.cols(), 3, blend(layers))
    }
