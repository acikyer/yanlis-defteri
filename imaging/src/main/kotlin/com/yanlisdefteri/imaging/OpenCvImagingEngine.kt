package com.yanlisdefteri.imaging

import com.yanlisdefteri.core.edit.EditRecipe
import com.yanlisdefteri.core.edit.NormRect
import com.yanlisdefteri.imaging.hash.featureHash
import com.yanlisdefteri.imaging.hash.featureSimilarity
import com.yanlisdefteri.imaging.layout.blocksOf
import com.yanlisdefteri.imaging.layout.contentOf
import com.yanlisdefteri.imaging.layout.quarterTurnsOf
import com.yanlisdefteri.imaging.layout.snap
import com.yanlisdefteri.imaging.ops.resized
import com.yanlisdefteri.imaging.ops.rotateQuarter
import com.yanlisdefteri.imaging.ops.toGray
import com.yanlisdefteri.imaging.ops.withMats
import com.yanlisdefteri.imaging.pipeline.Processor
import com.yanlisdefteri.imaging.pipeline.pixelRect
import com.yanlisdefteri.imaging.quality.measureQuality
import com.yanlisdefteri.imaging.text.textScale
import org.opencv.core.Mat
import org.opencv.core.Rect

private fun normalized(
    rect: Rect,
    width: Int,
    height: Int,
) = NormRect(
    rect.x.toDouble() / width,
    rect.y.toDouble() / height,
    (rect.x + rect.width).toDouble() / width,
    (rect.y + rect.height).toDouble() / height,
)

class OpenCvImagingEngine(
    loader: NativeLoader,
) : ImagingEngine {
    private val processor = Processor()

    init {
        loader.load()
    }

    override fun measure(photo: PhotoInput): PhotoQuality = measureQuality(photo.bgr)

    override fun detectQuarterTurns(photo: PhotoInput): Int = if (photo.bgr.empty()) 0 else quarterTurnsOf(photo.bgr)

    private fun <T> onUpright(
        photo: PhotoInput,
        quarterTurns: Int,
        block: (Mat) -> T,
    ): T =
        withMats { m ->
            val upright = m.track(rotateQuarter(photo.bgr, quarterTurns))
            val gray = m.track(toGray(upright))
            // results are normalized, so working on a copy sized to the print changes nothing else
            val scale = textScale(gray)
            block(if (scale < 1) m.track(resized(gray, scale)) else gray)
        }

    override fun proposeRegions(
        photo: PhotoInput,
        quarterTurns: Int,
    ): List<NormRect> =
        onUpright(photo, quarterTurns) { gray ->
            blocksOf(contentOf(gray), gray.cols(), gray.rows()).map { normalized(it, gray.cols(), gray.rows()) }
        }

    override fun snapCrop(
        photo: PhotoInput,
        quarterTurns: Int,
        approx: NormRect,
    ): NormRect =
        onUpright(photo, quarterTurns) { gray ->
            val rough = pixelRect(approx, gray.cols(), gray.rows())
            val snapped = snap(contentOf(gray), rough, gray.cols(), gray.rows())
            normalized(snapped ?: rough, gray.cols(), gray.rows())
        }

    override fun process(
        photo: PhotoInput,
        recipe: EditRecipe,
    ): ProcessedImage = processor.process(photo, recipe)

    override fun contentHash(image: Mat): ByteArray = featureHash(image)

    override fun similarity(
        a: ByteArray,
        b: ByteArray,
    ): Double = featureSimilarity(a, b)
}
