package com.yanlisdefteri.app.processing.editor

import com.yanlisdefteri.app.processing.PhotoEditor
import com.yanlisdefteri.app.processing.PhotoSession
import com.yanlisdefteri.app.processing.RenderedQuestion
import com.yanlisdefteri.core.edit.EditRecipe
import com.yanlisdefteri.core.edit.NormRect
import com.yanlisdefteri.core.model.RetakeReason
import com.yanlisdefteri.data.db.PhotoEntity
import com.yanlisdefteri.data.files.FileStore
import com.yanlisdefteri.data.question.QuestionImage
import com.yanlisdefteri.imaging.ImagingEngine
import com.yanlisdefteri.imaging.PhotoInput
import com.yanlisdefteri.imaging.ProcessedImage
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.opencv.android.Utils
import org.opencv.core.Mat
import org.opencv.imgproc.Imgproc

/** [engine] kurulduğunda OpenCV yüklenmiş olur. */
class ImagingPhotoEditor(
    private val engine: ImagingEngine,
    private val files: FileStore,
    private val dispatcher: CoroutineDispatcher,
) : PhotoEditor {
    private val writer = QuestionImageWriter(engine, files)

    override suspend fun open(photo: PhotoEntity): PhotoSession {
        val decoded = withContext(Dispatchers.IO) { decodePhoto(files.file(photo.originalFile)) }
        return try {
            dispatcher.produce { Session(PhotoInput(toBgr(decoded), decoded.focal35mm)) }
        } finally {
            decoded.bitmap.recycle()
        }
    }

    private fun toBgr(decoded: DecodedPhoto): Mat {
        val rgba = Mat()
        val bgr = Mat()
        var converted = false
        try {
            Utils.bitmapToMat(decoded.bitmap, rgba)
            Imgproc.cvtColor(rgba, bgr, Imgproc.COLOR_RGBA2BGR)
            converted = true
            return bgr
        } finally {
            rgba.release()
            if (!converted) bgr.release()
        }
    }

    private inner class Session(
        private val input: PhotoInput,
    ) : PhotoSession {
        override suspend fun inspect(): RetakeReason? = withContext(dispatcher) { retakeReasonOf(engine.measure(input)) }

        override suspend fun quarterTurns(): Int = withContext(dispatcher) { engine.detectQuarterTurns(input) }

        override suspend fun regions(turns: Int): List<NormRect> = withContext(dispatcher) { engine.proposeRegions(input, turns) }

        override suspend fun analysisJpeg(): ByteArray =
            withContext(dispatcher) { scaledJpeg(input.bgr, VISION_LONG_SIDE, VISION_QUALITY) }

        override suspend fun render(recipe: EditRecipe): RenderedQuestion =
            dispatcher.produce { Rendered(engine.process(input, recipe), recipe) }

        override fun close() = input.bgr.release()
    }

    private inner class Rendered(
        private val processed: ProcessedImage,
        private val recipe: EditRecipe,
    ) : RenderedQuestion {
        override suspend fun checkJpeg(): ByteArray =
            withContext(dispatcher) { scaledJpeg(processed.image, VISION_LONG_SIDE, VISION_QUALITY) }

        override suspend fun save(): QuestionImage {
            val encoded = withContext(dispatcher) { writer.encode(processed) }
            return withContext(Dispatchers.IO) { writer.store(encoded, recipe) }
        }

        override fun close() = processed.image.release()
    }
}
