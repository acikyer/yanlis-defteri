package com.yanlisdefteri.app.ui.edit

import android.graphics.Bitmap
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import com.yanlisdefteri.core.edit.EditRecipe
import com.yanlisdefteri.core.edit.NormRect
import com.yanlisdefteri.imaging.ImagingEngine
import com.yanlisdefteri.imaging.PhotoInput
import com.yanlisdefteri.imaging.ProcessWarning
import com.yanlisdefteri.imaging.ProcessedImage
import com.yanlisdefteri.imaging.enhance.hasColor
import com.yanlisdefteri.imaging.ops.bytes
import com.yanlisdefteri.imaging.ops.percentile
import com.yanlisdefteri.imaging.ops.resized
import com.yanlisdefteri.imaging.ops.rotateQuarter
import com.yanlisdefteri.imaging.ops.toGray
import com.yanlisdefteri.imaging.ops.withMats
import com.yanlisdefteri.imaging.pipeline.dpiOf
import com.yanlisdefteri.imaging.pipeline.pixelRect
import org.opencv.core.Mat
import org.opencv.core.Rect

private const val SCREEN_EDGE = 2048
private const val MEDIAN = 0.5
private const val REFERENCE_HEIGHT = 1000.0
private const val OPAQUE = -0x1000000
private const val BYTE = 0xff
private const val RED_SHIFT = 16
private const val GREEN_SHIFT = 8
private const val COLOR_CHANNELS = 3
private const val RED_OFFSET = 2
private const val QUARTERS = 4
private const val HALF_TURN = 2
private const val THREE_QUARTERS = 3

/** Orijinal tarif motorun temizliğinden geçmez; alan dik fotoğraftan olduğu gibi alınır. */
internal fun ImagingEngine.render(
    photo: PhotoInput,
    recipe: EditRecipe,
    sourceDpi: Int,
): ProcessedImage = if (recipe.isOriginal()) cut(photo, recipe, sourceDpi) else process(photo, recipe)

private fun cut(
    photo: PhotoInput,
    recipe: EditRecipe,
    sourceDpi: Int,
): ProcessedImage =
    withMats { m ->
        val source = photo.bgr
        val turns = recipe.quarterTurns
        val view = m.track(source.submat(sourceRect(recipe.area(), source.cols(), source.rows(), turns)))
        // Önce kırpılır, sonra döndürülür: tam boy fotoğrafın ikinci kopyası oluşmaz.
        val image = if (Math.floorMod(turns, QUARTERS) == 0) view.clone() else rotateQuarter(view, turns)
        val gray = m.track(toGray(image))
        val level = percentile(gray.bytes(), MEDIAN)
        // Motorun dpi hesabının tersi: tam çözünürlükteki harf yüksekliği.
        val textHeight = sourceDpi * REFERENCE_HEIGHT / dpiOf(REFERENCE_HEIGHT)
        val warnings =
            if (printQuality(sourceDpi) == PrintQuality.POOR) setOf(ProcessWarning.LOW_RESOLUTION) else emptySet()
        ProcessedImage(image, textHeight, sourceDpi, hasColor(image), false, 0.0, level, warnings)
    }

/** Dönmüş görüntüdeki alanın, dönmemiş [width] x [height] fotoğraftaki pikselleri. */
private fun sourceRect(
    area: NormRect,
    width: Int,
    height: Int,
    turns: Int,
): Rect {
    val quarter = Math.floorMod(turns, QUARTERS)
    val sideways = quarter % HALF_TURN == 1
    val turned = pixelRect(area, if (sideways) height else width, if (sideways) width else height)
    return when (quarter) {
        1 -> Rect(turned.y, height - turned.x - turned.width, turned.height, turned.width)
        HALF_TURN -> Rect(width - turned.x - turned.width, height - turned.y - turned.height, turned.width, turned.height)
        THREE_QUARTERS -> Rect(width - turned.y - turned.height, turned.x, turned.height, turned.width)
        else -> turned
    }
}

internal fun <T> ProcessedImage.use(block: (ProcessedImage) -> T): T =
    try {
        block(this)
    } finally {
        image.release()
    }

/** Android'e özgü dönüştürücü kullanılmaz; aynı kod masaüstü OpenCV ile de sınanır. */
internal fun Mat.toImageBitmap(): ImageBitmap =
    withMats { m ->
        val scale = SCREEN_EDGE.toDouble() / maxOf(cols(), rows())
        val view = if (scale < 1) m.track(resized(this, scale)) else this
        val data = view.bytes()
        val channels = view.channels()
        val pixels =
            IntArray(view.cols() * view.rows()) {
                val at = it * channels
                val blue = data[at].toInt() and BYTE
                val color = channels >= COLOR_CHANNELS
                val green = if (color) data[at + 1].toInt() and BYTE else blue
                val red = if (color) data[at + RED_OFFSET].toInt() and BYTE else blue
                OPAQUE or (red shl RED_SHIFT) or (green shl GREEN_SHIFT) or blue
            }
        Bitmap.createBitmap(pixels, view.cols(), view.rows(), Bitmap.Config.ARGB_8888).asImageBitmap()
    }

internal fun PhotoInput.uprightBitmap(quarterTurns: Int): ImageBitmap =
    withMats { m -> m.track(rotateQuarter(bgr, quarterTurns)).toImageBitmap() }
