package com.yanlisdefteri.imaging

import com.yanlisdefteri.core.edit.EditRecipe
import com.yanlisdefteri.core.edit.NormRect
import com.yanlisdefteri.core.edit.QualityIssue
import com.yanlisdefteri.core.edit.QualityVerdict
import org.opencv.core.Mat

/** Loads the OpenCV native library; the caller decides how (System.loadLibrary, OpenCVLoader, openpnp). */
fun interface NativeLoader {
    fun load()
}

/** [bgr] has EXIF orientation applied; it is not necessarily upright. */
class PhotoInput(
    val bgr: Mat,
    val focal35mm: Double?,
)

data class PhotoQuality(
    val verdict: QualityVerdict,
    val issues: Set<QualityIssue>,
    val blurScore: Double,
    val brightness: Double,
    val glareBox: NormRect?,
    val estimatedDpi: Int,
)

enum class ProcessWarning { FLATTEN_SKIPPED, LOW_RESOLUTION, CORNERS_REJECTED }

/** [image] is owned by the caller and must be released; 1 channel when gray, 3 (BGR) when colored. */
@Suppress("LongParameterList")
class ProcessedImage(
    val image: Mat,
    val textHeightPx: Double,
    val sourceDpi: Int,
    val hasColor: Boolean,
    val flattened: Boolean,
    val residualTiltDeg: Double,
    val backgroundLevel: Int,
    val warnings: Set<ProcessWarning>,
)

interface ImagingEngine {
    fun measure(photo: PhotoInput): PhotoQuality

    fun detectQuarterTurns(photo: PhotoInput): Int

    fun proposeRegions(
        photo: PhotoInput,
        quarterTurns: Int,
    ): List<NormRect>

    fun snapCrop(
        photo: PhotoInput,
        quarterTurns: Int,
        approx: NormRect,
    ): NormRect

    fun process(
        photo: PhotoInput,
        recipe: EditRecipe,
    ): ProcessedImage

    /** Feature points of a processed question image; only [similarity] reads the bytes. */
    fun contentHash(image: Mat): ByteArray

    /** 0..1 share of agreeing points spread over the question; 0 for unrelated ones and for hashes it cannot read. */
    fun similarity(
        a: ByteArray,
        b: ByteArray,
    ): Double
}
