package com.yanlisdefteri.app.ui.edit

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext

private val QUESTION_TOPS = listOf(40 to 320, 350 to 560, 590 to 760)

/** Kodla çizilen örnek sayfa: üç soru, istenirse gölgeli ve gri. */
fun pageImage(
    paper: Int = Color.WHITE,
    width: Int = 600,
    height: Int = 800,
): ImageBitmap {
    val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bitmap)
    canvas.drawColor(paper)
    val ink = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.BLACK }
    ink.textSize = 24f
    QUESTION_TOPS.forEachIndexed { index, (top, _) ->
        canvas.drawText("${index + 1}. Bir torbada 4 kırmızı bilye vardır.", 40f, top + 40f, ink)
        canvas.drawText("Çekilen bilyenin mavi olma olasılığı?", 40f, top + 78f, ink)
        canvas.drawText("A) 2/5    B) 1/2    C) 3/5    D) 2/3", 40f, top + 130f, ink)
    }
    return bitmap.asImageBitmap()
}

val AUTOMATIC = EditSettings(shadow = 70)

val THREE_FRAMES =
    listOf(
        CropFrame("1", CropBox(0.04f, 0.04f, 0.96f, 0.40f)),
        CropFrame("2", CropBox(0.04f, 0.43f, 0.96f, 0.70f)),
        CropFrame(null, CropBox(0.04f, 0.73f, 0.96f, 0.95f)),
    )

class FakeEditGateway : EditGateway {
    var source: EditSource? = EditSource("7", AUTOMATIC, AUTOMATIC, aiAdjusted = true)
    var cropSource: CropSource? = CropSource(pageImage(), THREE_FRAMES)
    var dpi = 320
    var failLoad = false
    var failPreview = false
    var failSave = false
    var stale = false

    /** Doluysa önizleme/kayıt bu tamamlanana kadar bekler. */
    var previewGate: CompletableDeferred<Unit>? = null
    var saveGate: CompletableDeferred<Unit>? = null
    val previews = mutableListOf<EditSettings>()
    val applied = mutableListOf<EditSettings>()
    val splits = mutableListOf<List<CropFrame>>()

    override suspend fun load(questionId: String): EditSource? {
        check(!failLoad) { "okunamadı" }
        return source
    }

    override suspend fun preview(
        questionId: String,
        settings: EditSettings,
    ): EditPreview {
        previews += settings
        val number = previews.size
        // Gerçek görüntü işleme iptali dinlemez.
        previewGate?.let { withContext(NonCancellable) { it.await() } }
        check(!failPreview) { "işlenemedi" }
        return EditPreview(pageImage(Color.rgb(170, 165, 150)), pageImage(), dpi + number - 1)
    }

    override suspend fun apply(
        questionId: String,
        settings: EditSettings,
    ) {
        applied += settings
        saveGate?.await()
        check(!failSave) { "yazılamadı" }
    }

    override suspend fun loadPhoto(photoId: String): CropSource? {
        check(!failLoad) { "okunamadı" }
        return cropSource
    }

    override suspend fun split(
        photoId: String,
        frames: List<CropFrame>,
    ): Boolean {
        splits += frames
        saveGate?.await()
        check(!failSave) { "yazılamadı" }
        return !stale
    }
}
