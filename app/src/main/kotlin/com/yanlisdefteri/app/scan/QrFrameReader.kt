package com.yanlisdefteri.app.scan

import com.google.zxing.BinaryBitmap
import com.google.zxing.DecodeHintType
import com.google.zxing.NotFoundException
import com.google.zxing.PlanarYUVLuminanceSource
import com.google.zxing.Result
import com.google.zxing.common.HybridBinarizer
import com.google.zxing.multi.qrcode.QRCodeMultiReader
import com.google.zxing.qrcode.detector.FinderPattern
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.max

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

class QrFrameReader {
    private val reader = QRCodeMultiReader()
    private val hints = mapOf(DecodeHintType.TRY_HARDER to true)

    /** Merkeze en yakın kod ilk sıradadır. */
    fun read(frame: LuminanceFrame): List<DetectedCode> {
        val crop = frame.crop
        val pixels = tightPixels(frame)
        val source = PlanarYUVLuminanceSource(pixels, crop.width, crop.height, 0, 0, crop.width, crop.height, false)
        return decode(BinaryBitmap(HybridBinarizer(source)))
            .mapNotNull { result -> outline(result)?.let { result.text to it } }
            .sortedBy { (_, corners) -> distanceToCentre(corners, crop) }
            .map { (content, corners) -> DetectedCode(content, corners.map { upright(it, crop, frame.rotationDegrees) }) }
    }

    private fun decode(bitmap: BinaryBitmap): List<Result> =
        try {
            reader.decodeMultiple(bitmap, hints).toList()
        } catch (
            // Karede kod olmaması olağan durumdur.
            @Suppress("SwallowedException") absent: NotFoundException,
        ) {
            emptyList()
        }

    private fun tightPixels(frame: LuminanceFrame): ByteArray {
        val crop = frame.crop
        val pixels = ByteArray(crop.width * crop.height)
        for (row in 0 until crop.height) {
            val start = (crop.top + row) * frame.rowStride + crop.left
            frame.data.copyInto(pixels, row * crop.width, start, start + crop.width)
        }
        return pixels
    }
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
