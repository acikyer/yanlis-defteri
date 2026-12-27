package com.yanlisdefteri.app.e2e.paper

import android.graphics.Bitmap
import com.yanlisdefteri.app.testing.samples.SampleImages
import com.yanlisdefteri.app.testing.samples.SamplePage
import java.io.ByteArrayOutputStream
import java.io.File

private val photo by lazy {
    val full = SampleImages.bitmap(SamplePage.SHADOW)
    val scaled = Bitmap.createScaledBitmap(full, 1500, 2000, true)
    val output = ByteArrayOutputStream()
    check(scaled.compress(Bitmap.CompressFormat.PNG, 100, output)) { "Görsel yazılamadı" }
    output.toByteArray()
}

/** Gölgeli, yüksek çözünürlüklü soru fotoğrafı. */
internal fun writePhoto(file: File) = file.writeBytes(photo)
