package com.yanlisdefteri.app.e2e.processing

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import com.yanlisdefteri.app.testing.samples.SampleImages
import com.yanlisdefteri.app.testing.samples.SamplePage
import com.yanlisdefteri.app.testing.samples.SampleQuestions
import java.io.File

private const val SMALL_WIDTH = 1200
private const val SMALL_HEIGHT = 1600
private const val MARGIN = 0.06f
private const val QUALITY = 90

// Tek satırlık 3. soru küçük sayfada seyrek kalır ve telefondaki ölçüm onu bulanık sayar.
private const val SMALL_PAGE_QUESTIONS = 2

// SamplePage.BLURRED gerçek kalite ölçümünden geçer; bulanık sayılması için daha sert küçültme gerekir.
private const val BLUR_SCALE = 32

/** Kodla çizilen sayfa dosyaları. */
class ProcessingPages(
    private val directory: File,
) {
    private var count = 0

    fun sample(page: SamplePage): File = SampleImages.write(page, next())

    /** Tek soruluk küçük sayfa; [index] iki uydurma sorudan birini seçer. */
    fun question(index: Int = 0): File {
        val bitmap = Bitmap.createBitmap(SMALL_WIDTH, SMALL_HEIGHT, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        canvas.drawColor(Color.rgb(250, 249, 244))
        SampleQuestions.all[index % SMALL_PAGE_QUESTIONS].draw(
            canvas,
            left = SMALL_WIDTH * MARGIN,
            top = SMALL_HEIGHT * MARGIN,
            width = SMALL_WIDTH * (1 - 2 * MARGIN),
        )
        return save(bitmap)
    }

    fun unreadablyBlurred(): File {
        val sharp = SampleImages.bitmap(SamplePage.CLEAN)
        val small = Bitmap.createScaledBitmap(sharp, sharp.width / BLUR_SCALE, sharp.height / BLUR_SCALE, true)
        val blurred = Bitmap.createScaledBitmap(small, sharp.width, sharp.height, true)
        sharp.recycle()
        small.recycle()
        return save(blurred)
    }

    fun delete() {
        check(!directory.exists() || directory.deleteRecursively()) { "Örnek sayfalar silinemedi" }
    }

    private fun next(): File {
        check(directory.isDirectory || directory.mkdirs()) { "Örnek sayfa klasörü açılamadı" }
        return File(directory, "sayfa-${count++}.jpg")
    }

    private fun save(bitmap: Bitmap): File {
        val file = next()
        file.outputStream().use { check(bitmap.compress(Bitmap.CompressFormat.JPEG, QUALITY, it)) { "JPEG yazılamadı" } }
        bitmap.recycle()
        return file
    }
}
