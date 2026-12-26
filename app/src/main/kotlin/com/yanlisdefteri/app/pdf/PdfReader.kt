package com.yanlisdefteri.app.pdf

import android.graphics.Bitmap
import android.net.Uri
import kotlin.math.roundToInt

private const val DPI = 300
private const val POINTS_PER_INCH = 72
private const val MAX_SIDE_PX = 4096
private const val MAX_PREVIEW_SIDE_PX = 2048
private const val A4_SHORT_PT = 595
private const val A4_LONG_PT = 842
private const val A4_SHORT_PX = 2480
private const val A4_LONG_PX = 3508

enum class PdfProblem { ENCRYPTED, CORRUPT, EMPTY, MISSING }

class PdfOpenException(
    val problem: PdfProblem,
    cause: Throwable? = null,
) : Exception(problem.name, cause)

interface PdfReader {
    /** Açılamazsa [PdfOpenException] atar. */
    suspend fun open(uri: Uri): PdfFile
}

/** Sayfalar sıfırdan sayılır; çizimler sırayla yapılır. */
interface PdfFile {
    val name: String
    val pageCount: Int

    suspend fun preview(
        page: Int,
        widthPx: Int,
    ): Bitmap

    suspend fun printImage(page: Int): Bitmap

    suspend fun close()
}

data class PixelSize(
    val width: Int,
    val height: Int,
)

/** 300 dpi karşılığı; uzun kenar 4096 pikseli geçmez. */
fun printSize(
    widthPt: Int,
    heightPt: Int,
): PixelSize =
    when {
        // Sayfa ölçüsü tam sayı punto geldiğinden A4 yuvarlamayla bir iki piksel kayar.
        isNear(widthPt, A4_SHORT_PT) && isNear(heightPt, A4_LONG_PT) -> PixelSize(A4_SHORT_PX, A4_LONG_PX)

        isNear(widthPt, A4_LONG_PT) && isNear(heightPt, A4_SHORT_PT) -> PixelSize(A4_LONG_PX, A4_SHORT_PX)

        else -> scaledSize(widthPt, heightPt)
    }

/** İstenen genişlik; çok uzun ya da dar sayfada uzun kenar sınırlanır. */
fun previewSize(
    widthPt: Int,
    heightPt: Int,
    widthPx: Int,
): PixelSize {
    val requested = widthPx.toDouble() / maxOf(widthPt, 1)
    return scaled(widthPt, heightPt, minOf(requested, longSideScale(widthPt, heightPt, MAX_PREVIEW_SIDE_PX)))
}

private fun longSideScale(
    widthPt: Int,
    heightPt: Int,
    maxSidePx: Int,
): Double = maxSidePx.toDouble() / maxOf(widthPt, heightPt, 1)

private fun scaled(
    widthPt: Int,
    heightPt: Int,
    scale: Double,
): PixelSize = PixelSize((widthPt * scale).roundToInt().coerceAtLeast(1), (heightPt * scale).roundToInt().coerceAtLeast(1))

private fun scaledSize(
    widthPt: Int,
    heightPt: Int,
): PixelSize = scaled(widthPt, heightPt, minOf(DPI.toDouble() / POINTS_PER_INCH, longSideScale(widthPt, heightPt, MAX_SIDE_PX)))

private fun isNear(
    value: Int,
    target: Int,
): Boolean = value in target - 1..target + 1
