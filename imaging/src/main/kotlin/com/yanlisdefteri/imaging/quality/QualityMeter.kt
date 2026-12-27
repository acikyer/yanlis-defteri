// Sayılar görüntü işleme eşikleridir; kullanıldıkları hesabın yanında okunur.
@file:Suppress("MagicNumber")

package com.yanlisdefteri.imaging.quality

import com.yanlisdefteri.core.edit.QualityIssue
import com.yanlisdefteri.core.edit.QualityVerdict
import com.yanlisdefteri.imaging.PhotoQuality
import com.yanlisdefteri.imaging.ops.bytes
import com.yanlisdefteri.imaging.ops.median
import com.yanlisdefteri.imaging.ops.percentile
import com.yanlisdefteri.imaging.ops.releaseOnFailure
import com.yanlisdefteri.imaging.ops.resized
import com.yanlisdefteri.imaging.ops.toGray
import com.yanlisdefteri.imaging.ops.withMats
import com.yanlisdefteri.imaging.pipeline.dpiOf
import com.yanlisdefteri.imaging.text.Blob
import com.yanlisdefteri.imaging.text.glyphsOf
import com.yanlisdefteri.imaging.text.textScale
import org.opencv.core.Core
import org.opencv.core.CvType
import org.opencv.core.Mat
import org.opencv.core.Rect
import org.opencv.imgproc.Imgproc
import kotlin.math.sqrt

private const val MIN_SIDE = 400
private const val MIN_GLYPHS = 15
private const val BLUR_RETAKE = 0.12
private const val BLUR_SOFT = 0.24

// blurred words merge and pass for large print, so shrinking to letter size may forgive only this much
private const val SHRINK_CREDIT = 0.95
private const val DARK_RETAKE = 70
private const val DARK_SOFT = 120
private const val DPI_RETAKE = 130
private const val DPI_SOFT = 180
private const val GLARE_RETAKE = 0.05
private const val TILES = 4
private const val SMALL_TILE = 64
private const val EDGE_LEVEL = 0.05

// a tile with just a page border says nothing about how sharp the print is
private const val EDGE_SHARE = 0.015

private class Sharpness(
    val score: Double,
    val printed: Boolean,
)

/** Edge steepness relative to local contrast: about 0.5 for a crisp edge, falling with blur. */
private fun sharpnessOf(
    gray: Mat,
    area: Rect,
): Sharpness? =
    withMats { m ->
        val tile = m.track(gray.submat(area))
        val values = tile.bytes()
        val contrast = percentile(values, 0.98) - percentile(values, 0.02)
        if (contrast < 40) return@withMats null
        val dx = m.mat()
        val dy = m.mat()
        Imgproc.Sobel(tile, dx, CvType.CV_32F, 1, 0, 3, 0.125)
        Imgproc.Sobel(tile, dy, CvType.CV_32F, 0, 1, 3, 0.125)
        val magnitude = m.mat()
        Core.magnitude(dx, dy, magnitude)
        magnitude.convertTo(magnitude, CvType.CV_8U)
        val steep = magnitude.bytes()
        val edges = steep.count { (it.toInt() and 0xff) > EDGE_LEVEL * contrast }
        Sharpness(percentile(steep, 0.995).toDouble() / contrast, edges >= EDGE_SHARE * steep.size)
    }

private fun medianScore(scores: List<Sharpness>): Double? =
    if (scores.isEmpty()) null else median(DoubleArray(scores.size) { scores[it].score })

/** Median over tiles, so that a sharp background object does not hide blurred text. */
private fun blurScore(gray: Mat): Double? {
    val w = gray.cols() * 3 / 4 / TILES
    val h = gray.rows() * 3 / 4 / TILES
    val central =
        (0 until TILES * TILES).mapNotNull {
            sharpnessOf(gray, Rect(gray.cols() / 8 + it % TILES * w, gray.rows() / 8 + it / TILES * h, w, h))
        }
    val printed = central.filter { it.printed }
    if (printed.isNotEmpty()) return medianScore(printed)
    // a short question on a bare page lies outside the central tiles, so its print is sought everywhere
    val everywhere = ArrayList<Sharpness>()
    for (y in 0 until gray.rows() step SMALL_TILE) {
        for (x in 0 until gray.cols() step SMALL_TILE) {
            val area = Rect(x, y, minOf(SMALL_TILE, gray.cols() - x), minOf(SMALL_TILE, gray.rows() - y))
            sharpnessOf(gray, area)?.let { everywhere.add(it) }
        }
    }
    return medianScore(everywhere.filter { it.printed }) ?: medianScore(central + everywhere)
}

/** The score at letter size, held down by the one of the photo itself when that was shrunk. */
private fun blurOf(
    gray: Mat,
    unshrunk: Mat?,
    scale: Double,
): Double? {
    val score = blurScore(gray)
    // a finer photo is softer per pixel, though no less readable
    val whole = unshrunk?.let { blurScore(it) }
    return if (score == null || whole == null) score else minOf(score, whole / (SHRINK_CREDIT * sqrt(scale)))
}

private fun verdictOf(
    retake: Set<QualityIssue>,
    soft: Set<QualityIssue>,
): QualityVerdict =
    when {
        retake.isNotEmpty() -> QualityVerdict.RETAKE
        soft.isNotEmpty() -> QualityVerdict.SOFT
        else -> QualityVerdict.GOOD
    }

fun measureQuality(bgr: Mat): PhotoQuality {
    if (bgr.empty() || minOf(bgr.cols(), bgr.rows()) < MIN_SIDE) {
        return PhotoQuality(QualityVerdict.RETAKE, setOf(QualityIssue.TOO_SMALL), 0.0, 0.0, null, 0)
    }
    val full = toGray(bgr)
    val scale = full.releaseOnFailure { textScale(full) }
    val gray = if (scale < 1) full.releaseOnFailure { resized(full, scale) } else full
    val paper: Int
    val glyphs: List<Blob>
    val blur: Double?
    val glare: Glare
    try {
        paper = percentile(gray.bytes(), 0.9)
        glyphs = glyphsOf(gray)
        blur = blurOf(gray, full.takeIf { scale < 1 }, scale)
        glare = glareOf(gray, percentile(gray.bytes(), 0.5))
    } finally {
        gray.release()
        if (scale < 1) full.release()
    }
    val height = if (glyphs.size < MIN_GLYPHS) 0.0 else median(DoubleArray(glyphs.size) { glyphs[it].h.toDouble() })
    val dpi = if (height == 0.0) 0 else dpiOf(height / scale)
    val retake = HashSet<QualityIssue>()
    val soft = HashSet<QualityIssue>()

    fun judge(
        issue: QualityIssue,
        isRetake: Boolean,
        isSoft: Boolean,
    ) {
        if (isRetake) {
            retake.add(issue)
        } else if (isSoft) {
            soft.add(issue)
        }
    }
    judge(QualityIssue.DARK, paper < DARK_RETAKE, paper < DARK_SOFT)
    judge(QualityIssue.GLARE, glare.share > GLARE_RETAKE, glare.box != null)
    // no contrast anywhere means there is nothing to call blurred; NO_TEXT covers it
    if (blur != null) judge(QualityIssue.BLURRY, blur < BLUR_RETAKE, blur < BLUR_SOFT)
    judge(QualityIssue.NO_TEXT, glyphs.size < MIN_GLYPHS, false)
    if (dpi > 0) judge(QualityIssue.LOW_RESOLUTION, dpi < DPI_RETAKE, dpi < DPI_SOFT)
    return PhotoQuality(verdictOf(retake, soft), retake + soft, blur ?: 0.0, paper.toDouble(), glare.box, dpi)
}
