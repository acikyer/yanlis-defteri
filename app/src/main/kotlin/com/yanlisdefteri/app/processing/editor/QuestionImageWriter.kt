package com.yanlisdefteri.app.processing.editor

import com.yanlisdefteri.core.edit.EditRecipe
import com.yanlisdefteri.data.files.FileStore
import com.yanlisdefteri.data.files.StoreFolder
import com.yanlisdefteri.data.question.QuestionImage
import com.yanlisdefteri.imaging.ImagingEngine
import com.yanlisdefteri.imaging.ProcessWarning
import com.yanlisdefteri.imaging.ProcessedImage
import org.opencv.imgcodecs.Imgcodecs

private const val COLOR_QUALITY = 95
private const val THUMB_LONG_SIDE = 480
private const val THUMB_QUALITY = 85

internal data class ImageMeasures(
    val widthPx: Int,
    val heightPx: Int,
    val textHeightPx: Double,
    val sourceDpi: Int,
    val hasColor: Boolean,
    val lowQuality: Boolean,
)

/** Kodlanmış soru görseli; dosya yolları [QuestionImageWriter.store] ile verilir. */
internal class EncodedQuestion(
    val image: ByteArray,
    val extension: String,
    val thumb: ByteArray,
    val contentHash: ByteArray,
    val measures: ImageMeasures,
)

/** İşlenmiş görüntüyü soru görseli ve küçük görsel olarak yazar; [ProcessedImage] çağıranındır. */
class QuestionImageWriter(
    private val engine: ImagingEngine,
    private val files: FileStore,
) {
    /** Engelleyicidir; ana iş parçacığında çağrılmaz. */
    fun write(
        image: ProcessedImage,
        recipe: EditRecipe,
    ): QuestionImage = store(encode(image), recipe)

    internal fun encode(image: ProcessedImage): EncodedQuestion {
        val mat = image.image
        // Gri yazı kayıpsız, renkli görsel JPEG saklanır.
        val gray = mat.channels() == 1
        return EncodedQuestion(
            image =
                if (gray) {
                    encodeImage(mat, "png")
                } else {
                    encodeImage(mat, "jpg", Imgcodecs.IMWRITE_JPEG_QUALITY, COLOR_QUALITY)
                },
            extension = if (gray) "png" else "jpg",
            thumb = scaledJpeg(mat, THUMB_LONG_SIDE, THUMB_QUALITY),
            contentHash = engine.contentHash(mat),
            measures =
                ImageMeasures(
                    widthPx = mat.cols(),
                    heightPx = mat.rows(),
                    textHeightPx = image.textHeightPx,
                    sourceDpi = image.sourceDpi,
                    hasColor = image.hasColor,
                    lowQuality = ProcessWarning.LOW_RESOLUTION in image.warnings,
                ),
        )
    }

    internal fun store(
        encoded: EncodedQuestion,
        recipe: EditRecipe,
    ): QuestionImage {
        val imageFile = files.write(StoreFolder.QUESTIONS, encoded.extension) { it.write(encoded.image) }
        var thumbFile: String? = null
        try {
            thumbFile = files.write(StoreFolder.THUMBS, "jpg") { it.write(encoded.thumb) }
        } finally {
            if (thumbFile == null) files.delete(listOf(imageFile))
        }
        val measures = encoded.measures
        return QuestionImage(
            recipe = recipe,
            imageFile = imageFile,
            thumbFile = checkNotNull(thumbFile),
            widthPx = measures.widthPx,
            heightPx = measures.heightPx,
            textHeightPx = measures.textHeightPx,
            sourceDpi = measures.sourceDpi,
            hasColor = measures.hasColor,
            lowQuality = measures.lowQuality,
            contentHash = encoded.contentHash,
        )
    }
}
