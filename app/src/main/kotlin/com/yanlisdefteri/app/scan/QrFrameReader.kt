package com.yanlisdefteri.app.scan

import com.google.zxing.BinaryBitmap
import com.google.zxing.DecodeHintType
import com.google.zxing.PlanarYUVLuminanceSource
import com.google.zxing.ReaderException
import com.google.zxing.Result
import com.google.zxing.common.HybridBinarizer
import com.google.zxing.multi.qrcode.QRCodeMultiReader
import com.google.zxing.qrcode.QRCodeReader
import com.google.zxing.qrcode.detector.FinderPattern
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min

/** Kameranın parlaklık düzlemi; [crop] önizlemede görünen bölgedir. */
class LuminanceFrame(
    val data: ByteArray,
    val width: Int,
    val height: Int,
    val rowStride: Int = width,
    val rotationDegrees: Int = 0,
    val crop: FrameCrop = FrameCrop(0, 0, width, height),
)

data class FrameCrop(
    val left: Int,
    val top: Int,
    val width: Int,
    val height: Int,
)

/** Dik duruşa çevrilmiş kırpılmış karede 0..1 aralığında nokta. */
data class FramePoint(
    val x: Float,
    val y: Float,
)

data class DetectedCode(
    val content: String,
    val corners: List<FramePoint>,
)

private const val FINDER_CENTRE_MODULES = 3.5f
private const val FINDER_COUNT = 3
private const val QUARTER_TURN = 90
private const val HALF_TURN = 180
private const val THREE_QUARTER_TURN = 270
private const val CENTRE_SHARE = 0.6f
internal const val FULL_SCAN_PERIOD = 4

/** Köşeleri karenin görünen bölgesine göre piksel olan okuma. */
private class Sighting(
    val content: String,
    val corners: List<Pair<Float, Float>>,
)

class QrFrameReader {
    private val single = QRCodeReader()
    private val multi = QRCodeMultiReader()
    private val hints = mapOf(DecodeHintType.TRY_HARDER to true)
    private var frames = 0

    /** Merkeze en yakın kod ilk sıradadır. */
    fun read(frame: LuminanceFrame): List<DetectedCode> {
        val crop = frame.crop
        val centre = readCentre(frame)
        // Tüm kare yavaştır; ortadaki kod okunurken kenardakiler için seyrek taranır.
        val everything = frames++ % FULL_SCAN_PERIOD == 0 || centre == null
        var others = if (everything) readAll(frame) else emptyList()
        // Çoklu okuyucu küçük eğik kodu kaçırabiliyor; tekli okuyucu yedektir.
        if (centre == null && others.isEmpty()) others = listOfNotNull(readSingle(frame, crop, 0, 0))
        return (listOfNotNull(centre) + others)
            .distinctBy { it.content }
            .sortedBy { distanceToCentre(it.corners, crop) }
            .map { seen -> DetectedCode(seen.content, seen.corners.map { upright(it, crop, frame.rotationDegrees) }) }
    }

    private fun readCentre(frame: LuminanceFrame): Sighting? {
        val crop = frame.crop
        val side = (min(crop.width, crop.height) * CENTRE_SHARE).toInt()
        val left = (crop.width - side) / 2
        val top = (crop.height - side) / 2
        return readSingle(frame, FrameCrop(crop.left + left, crop.top + top, side, side), left, top)
    }

    /** [left], [top] alanın görünen bölge içindeki yeridir. */
    private fun readSingle(
        frame: LuminanceFrame,
        area: FrameCrop,
        left: Int,
        top: Int,
    ): Sighting? {
        val result =
            try {
                single.decode(bitmap(frame, area), hints)
            } catch (
                // Kod olmaması ya da yarım kod olağan durumdur.
                @Suppress("SwallowedException") absent: ReaderException,
            ) {
                null
            }
        return result?.let { sighting(it, left, top) }
    }

    private fun readAll(frame: LuminanceFrame): List<Sighting> {
        val results: List<Result> =
            try {
                multi.decodeMultiple(bitmap(frame, frame.crop), hints).toList()
            } catch (
                // Karede kod olmaması olağan durumdur.
                @Suppress("SwallowedException") absent: ReaderException,
            ) {
                emptyList()
            }
        return results.mapNotNull { sighting(it, 0, 0) }
    }

    private fun bitmap(
        frame: LuminanceFrame,
        area: FrameCrop,
    ): BinaryBitmap {
        val source =
            PlanarYUVLuminanceSource(
                frame.data,
                frame.rowStride,
                frame.height,
                area.left,
                area.top,
                area.width,
                area.height,
                false,
            )
        return BinaryBitmap(HybridBinarizer(source))
    }

    private fun sighting(
        result: Result,
        left: Int,
        top: Int,
    ): Sighting? = outline(result)?.let { corners -> Sighting(result.text, corners.map { it.first + left to it.second + top }) }
}

/** ZXing köşe karelerinin merkezlerini verir; dış köşeler modül boyu kadar dışarı taşınarak bulunur. */
private fun outline(result: Result): List<Pair<Float, Float>>? {
    val points = result.resultPoints
    if (points.size < FINDER_COUNT) return null
    val (bottomLeft, topLeft, topRight) = points
    val across = hypot(topRight.x - topLeft.x, topRight.y - topLeft.y)
    val down = hypot(bottomLeft.x - topLeft.x, bottomLeft.y - topLeft.y)
    val ux = (topRight.x - topLeft.x) / across
    val uy = (topRight.y - topLeft.y) / across
    val vx = (bottomLeft.x - topLeft.x) / down
    val vy = (bottomLeft.y - topLeft.y) / down
    // Ölçülen modül boyu eksen boyuncadır; eğik kodda olduğundan büyük çıkar.
    val module =
        points
            .take(FINDER_COUNT)
            .filterIsInstance<FinderPattern>()
            .map { it.estimatedModuleSize }
            .average()
    val reach = FINDER_CENTRE_MODULES * module.toFloat() * max(abs(ux), abs(uy))

    fun corner(
        x: Float,
        y: Float,
        alongU: Int,
        alongV: Int,
    ) = x + reach * (alongU * ux + alongV * vx) to y + reach * (alongU * uy + alongV * vy)

    return listOf(
        corner(topLeft.x, topLeft.y, -1, -1),
        corner(topRight.x, topRight.y, 1, -1),
        corner(topRight.x + bottomLeft.x - topLeft.x, topRight.y + bottomLeft.y - topLeft.y, 1, 1),
        corner(bottomLeft.x, bottomLeft.y, -1, 1),
    )
}

private fun distanceToCentre(
    corners: List<Pair<Float, Float>>,
    crop: FrameCrop,
): Float {
    val x = corners.map { it.first }.average().toFloat()
    val y = corners.map { it.second }.average().toFloat()
    return hypot(x - crop.width / 2f, y - crop.height / 2f)
}

private fun upright(
    point: Pair<Float, Float>,
    crop: FrameCrop,
    rotationDegrees: Int,
): FramePoint {
    val x = point.first / crop.width
    val y = point.second / crop.height
    return when (rotationDegrees) {
        QUARTER_TURN -> FramePoint(1f - y, x)
        HALF_TURN -> FramePoint(1f - x, 1f - y)
        THREE_QUARTER_TURN -> FramePoint(y, 1f - x)
        else -> FramePoint(x, y)
    }
}
