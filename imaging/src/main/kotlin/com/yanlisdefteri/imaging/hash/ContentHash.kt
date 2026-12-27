// Sayılar görüntü işleme eşikleridir; kullanıldıkları hesabın yanında okunur.
@file:Suppress("MagicNumber")

package com.yanlisdefteri.imaging.hash

import com.yanlisdefteri.imaging.ops.Mats
import com.yanlisdefteri.imaging.ops.toGray
import com.yanlisdefteri.imaging.ops.withMats
import org.opencv.calib3d.Calib3d
import org.opencv.core.Core
import org.opencv.core.CvType
import org.opencv.core.Mat
import org.opencv.core.MatOfDMatch
import org.opencv.core.MatOfKeyPoint
import org.opencv.core.MatOfPoint2f
import org.opencv.core.Point
import org.opencv.core.Size
import org.opencv.features2d.BFMatcher
import org.opencv.features2d.ORB
import org.opencv.imgproc.Imgproc
import java.nio.ByteBuffer
import kotlin.math.hypot
import kotlin.math.roundToInt

private const val VERSION: Byte = 2
private const val WIDTH = 600.0
private const val MAX_POINTS = 400
private const val DESCRIPTOR = 32
private const val RECORD = 4 + DESCRIPTOR
private const val MAX_COORDINATE = 0xffff
private const val RATIO = 0.8f
private const val MIN_INLIERS = 15
private const val MIN_SCALE = 0.4
private const val MAX_SCALE = 2.5
private const val CELL = 30
private const val CELL_POINTS = 2
private const val MIN_SPREAD = 0.5

private class Features(
    val points: List<Point>,
    val descriptors: ByteArray,
)

/** Local feature points of the image: a version byte, then x, y and the ORB descriptor of each point. */
fun featureHash(image: Mat): ByteArray =
    withMats { m ->
        require(!image.empty()) { "Görüntü boş" }
        val gray = m.track(toGray(image))
        val small = m.mat()
        val height = maxOf(1, (gray.rows() * WIDTH / gray.cols()).toInt())
        Imgproc.resize(gray, small, Size(WIDTH, height.toDouble()), 0.0, 0.0, Imgproc.INTER_AREA)
        Imgproc.GaussianBlur(small, small, Size(0.0, 0.0), 1.5)
        val orb = ORB.create(MAX_POINTS, 1.2f, 6, 31, 0, 2, ORB.HARRIS_SCORE, 31, 10)
        val keys = m.track(MatOfKeyPoint())
        val descriptors = m.mat()
        orb.detectAndCompute(small, m.mat(), keys, descriptors)
        encode(keys, descriptors)
    }

private fun encode(
    keys: MatOfKeyPoint,
    descriptors: Mat,
): ByteArray {
    val points = keys.toArray()
    // ORB'nin nokta sayısı kesin tavan değildir; kareli zeminde binlerce eşit puanlı nokta döner.
    val strongest =
        points.indices
            .sortedWith(compareByDescending<Int> { points[it].response }.thenBy { points[it].pt.y }.thenBy { points[it].pt.x })
            .take(MAX_POINTS)
    val out = ByteBuffer.allocate(1 + strongest.size * RECORD).put(VERSION)
    val row = ByteArray(DESCRIPTOR)
    strongest.forEach { i ->
        val key = points[i]
        descriptors.get(i, 0, row)
        val (x, y) = listOf(key.pt.x, key.pt.y).map { it.roundToInt().coerceIn(0, MAX_COORDINATE).toShort() }
        out.putShort(x).putShort(y).put(row)
    }
    return out.array()
}

private fun decode(hash: ByteArray): Features? {
    val body = hash.size - 1
    val count = body / RECORD
    val whole = body % RECORD == 0 && count in 1..MAX_POINTS
    if (!whole || hash[0] != VERSION) return null
    val source = ByteBuffer.wrap(hash, 1, body)
    val descriptors = ByteArray(count * DESCRIPTOR)
    val points =
        List(count) { i ->
            val x = source.short.toInt() and MAX_COORDINATE
            val y = source.short.toInt() and MAX_COORDINATE
            source.get(descriptors, i * DESCRIPTOR, DESCRIPTOR)
            Point(x.toDouble(), y.toDouble())
        }
    return Features(points, descriptors)
}

/** Share of the points that agree on one placement of [a] on [b]; 1 for identical hashes, 0 when unrelated or unreadable. */
fun featureSimilarity(
    a: ByteArray,
    b: ByteArray,
): Double {
    val first = decode(a)
    val second = decode(b)
    return when {
        first == null || second == null -> 0.0
        a.contentEquals(b) -> 1.0
        else -> share(first, second)
    }
}

private fun share(
    first: Features,
    second: Features,
): Double {
    val agreeing = withMats { agreeing(it, first, second) }
    // ortak "Buna göre" satırı ve şık harfleri de eşleşir; aynı soruda eşleşme sorunun her yanına yayılır
    val same = agreeing.size >= MIN_INLIERS && spread(first.points, agreeing) >= MIN_SPREAD
    return if (same) agreeing.size.toDouble() / minOf(first.points.size, second.points.size) else 0.0
}

/** Points of [first] that survive one rotation, scale and shift; none when the scale is implausible. */
private fun agreeing(
    m: Mats,
    first: Features,
    second: Features,
): List<Point> {
    val pairs = matches(m, first, second)
    if (pairs.size < MIN_INLIERS) return emptyList()
    val source = pairs.map { first.points[it.first] }
    val from = m.track(MatOfPoint2f()).apply { fromList(source) }
    val to = m.track(MatOfPoint2f()).apply { fromList(pairs.map { second.points[it.second] }) }
    val mask = m.mat()
    Core.setRNGSeed(1)
    val transform = m.track(Calib3d.estimateAffinePartial2D(from, to, mask, Calib3d.RANSAC, 0.02 * WIDTH, 2000))
    val plausible = !transform.empty() && hypot(transform.get(0, 0)[0], transform.get(1, 0)[0]) in MIN_SCALE..MAX_SCALE
    return if (plausible) source.filterIndexed { i, _ -> mask.get(i, 0)[0] != 0.0 } else emptyList()
}

/** Share of the printed cells of the question that hold an agreeing point. */
private fun spread(
    points: List<Point>,
    agreeing: List<Point>,
): Double {
    val printed =
        points
            .groupingBy(::cell)
            .eachCount()
            .filterValues { it >= CELL_POINTS }
            .keys
    if (printed.isEmpty()) return 0.0
    val hit = agreeing.mapTo(HashSet(), ::cell)
    return printed.count { it in hit }.toDouble() / printed.size
}

private fun cell(point: Point): Pair<Int, Int> = point.x.toInt() / CELL to point.y.toInt() / CELL

/** Index pairs whose best match is clearly better than the second best. */
private fun matches(
    m: Mats,
    first: Features,
    second: Features,
): List<Pair<Int, Int>> {
    val found = ArrayList<MatOfDMatch>()
    BFMatcher.create(Core.NORM_HAMMING).knnMatch(descriptors(m, first), descriptors(m, second), found, 2)
    return found.mapNotNull { candidates ->
        val two = m.track(candidates).toArray()
        two
            .takeIf { it.size == 2 && it[0].distance < RATIO * it[1].distance }
            ?.let { it[0].queryIdx to it[0].trainIdx }
    }
}

private fun descriptors(
    m: Mats,
    features: Features,
): Mat {
    val out = m.track(Mat(features.points.size, DESCRIPTOR, CvType.CV_8UC1))
    out.put(0, 0, features.descriptors)
    return out
}
