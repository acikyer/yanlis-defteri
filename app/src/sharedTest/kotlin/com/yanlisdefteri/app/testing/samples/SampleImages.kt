package com.yanlisdefteri.app.testing.samples

import android.graphics.Bitmap
import android.graphics.BlurMaskFilter
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Shader
import androidx.exifinterface.media.ExifInterface
import java.io.File

enum class SamplePage {
    CLEAN,
    THREE_QUESTIONS,
    ROTATED,
    SHADOW,
    BLURRED,
    CUT_RIGHT,
    HAND_COVERED,

    /** [CLEAN] ile bayt bayt aynıdır. */
    DUPLICATE,

    /** Pikseller yan yatık, doğrusu EXIF yönünde. */
    SIDEWAYS_EXIF,
}

/** Uydurma sorulardan kâğıt fotoğrafı çizer; depoda görsel dosyası tutulmaz. */
object SampleImages {
    const val WIDTH = 3000
    const val HEIGHT = 4000
    private const val QUALITY = 90
    private const val TILT = 15f
<<<<<<< HEAD
    private const val BLUR_HALVINGS = 5
=======
    private const val BLUR_SCALE = 8
>>>>>>> origin/main

    fun write(
        page: SamplePage,
        file: File,
    ): File {
        val bitmap = bitmap(page)
        file.outputStream().use { check(bitmap.compress(Bitmap.CompressFormat.JPEG, QUALITY, it)) { "JPEG yazılamadı: $file" } }
        bitmap.recycle()
        if (page == SamplePage.SIDEWAYS_EXIF) {
            ExifInterface(file).apply {
                setAttribute(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_ROTATE_90.toString())
                saveAttributes()
            }
        }
        return file
    }

    fun bitmap(page: SamplePage): Bitmap =
        when (page) {
            SamplePage.CLEAN, SamplePage.DUPLICATE -> sheet(1)
            SamplePage.THREE_QUESTIONS -> sheet(SampleQuestions.all.size)
            SamplePage.ROTATED -> tilted(sheet(1))
            SamplePage.SHADOW -> sheet(1).also(::shade)
            SamplePage.BLURRED -> blurred(sheet(1))
            SamplePage.CUT_RIGHT -> cut(sheet(1))
            SamplePage.HAND_COVERED -> sheet(1).also(::coverWithHand)
            SamplePage.SIDEWAYS_EXIF -> transformed(sheet(1), Matrix().apply { setRotate(-90f) })
        }

    private fun sheet(questions: Int): Bitmap {
        val bitmap = Bitmap.createBitmap(WIDTH, HEIGHT, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        canvas.drawColor(Color.rgb(250, 249, 244))
        SampleQuestions.all.take(questions).forEachIndexed { index, question ->
            question.draw(canvas, left = 180f, top = 240f + index * 1240f, width = WIDTH - 360f)
        }
        return bitmap
    }

    private fun tilted(source: Bitmap): Bitmap {
        val result = Bitmap.createBitmap(WIDTH, HEIGHT, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(result)
        canvas.drawColor(Color.rgb(90, 74, 60))
        canvas.rotate(TILT, WIDTH / 2f, HEIGHT / 2f)
        canvas.drawBitmap(source, 0f, 0f, Paint(Paint.FILTER_BITMAP_FLAG))
        source.recycle()
        return result
    }

    private fun shade(bitmap: Bitmap) {
        val paint = Paint()
        val dark = Color.argb(170, 0, 0, 0)
        paint.shader = LinearGradient(0f, 0f, WIDTH.toFloat(), HEIGHT / 2f, Color.TRANSPARENT, dark, Shader.TileMode.CLAMP)
        Canvas(bitmap).drawPaint(paint)
    }

<<<<<<< HEAD
    // Yarıya indire indire küçültüp büyütmek her cihazda aynı ve ağır bir bulanıklık verir.
    private fun blurred(source: Bitmap): Bitmap {
        var small = source
        repeat(BLUR_HALVINGS) {
            val half = Bitmap.createScaledBitmap(small, small.width / 2, small.height / 2, true)
            small.recycle()
            small = half
        }
=======
    // Küçültüp büyütmek her cihazda aynı bulanıklığı verir.
    private fun blurred(source: Bitmap): Bitmap {
        val small = Bitmap.createScaledBitmap(source, WIDTH / BLUR_SCALE, HEIGHT / BLUR_SCALE, true)
        source.recycle()
>>>>>>> origin/main
        val result = Bitmap.createScaledBitmap(small, WIDTH, HEIGHT, true)
        small.recycle()
        return result
    }

    private fun cut(source: Bitmap): Bitmap {
        val result = Bitmap.createBitmap(WIDTH, HEIGHT, Bitmap.Config.ARGB_8888)
        // Kâğıt sağa kayar; yazının sağ tarafı kadrajın dışında kalır.
        Canvas(result).drawBitmap(source, WIDTH * 0.3f, 0f, null)
        source.recycle()
        return result
    }

    private fun coverWithHand(bitmap: Bitmap) {
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        paint.color = Color.rgb(205, 150, 120)
        paint.maskFilter = BlurMaskFilter(30f, BlurMaskFilter.Blur.NORMAL)
        val hand = Path()
        // El soru metni ile şıkların üstündedir; aksi halde örnek "kapatılmış" olmaz.
        hand.addOval(500f, 450f, 1900f, 1700f, Path.Direction.CW)
        hand.addRoundRect(200f, 280f, 1300f, 540f, 130f, 130f, Path.Direction.CW)
        hand.addRoundRect(150f, 620f, 1200f, 890f, 135f, 135f, Path.Direction.CW)
        hand.addRoundRect(1200f, 1300f, 2300f, 2600f, 200f, 200f, Path.Direction.CW)
        Canvas(bitmap).drawPath(hand, paint)
    }

    private fun transformed(
        source: Bitmap,
        matrix: Matrix,
    ): Bitmap = Bitmap.createBitmap(source, 0, 0, source.width, source.height, matrix, true).also { source.recycle() }
}
