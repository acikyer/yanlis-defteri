package com.yanlisdefteri.app.testing

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.test.platform.app.InstrumentationRegistry
import com.yanlisdefteri.app.exam.ExamQuestion
import com.yanlisdefteri.app.ui.components.LocalImageDispatcher
import kotlinx.coroutines.Dispatchers
import java.io.File

private val TOPICS = listOf("Olasılık", "Üçgenler", "Özdeşlikler", "Üslü İfadeler", "Veri Analizi")

fun testDirectory(name: String): File {
    val directory = File(InstrumentationRegistry.getInstrumentation().targetContext.cacheDir, "$name-${System.nanoTime()}")
    check(directory.mkdirs()) { "Test klasörü açılamadı: $directory" }
    return directory
}

fun questionImage(number: Int): File {
    val bitmap = Bitmap.createBitmap(600, 400, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bitmap)
    val paint =
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK
            textSize = 40f
        }
    canvas.drawColor(Color.WHITE)
    canvas.drawText("Bir torbada $number kırmızı bilye vardır.", 20f, 70f, paint)
    canvas.drawText("Mavi çekme olasılığı kaçtır?", 20f, 130f, paint)
    canvas.drawText("A) 1/2    B) 1/3    C) 2/5    D) 3/5", 20f, 330f, paint)
    val file = File(testDirectory("soru"), "$number.png")
    file.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
    return file
}

fun examQuestions(
    count: Int,
    image: File = File("/yok/yok.png"),
): List<ExamQuestion> = (1..count).map { ExamQuestion("$it", TOPICS[(it - 1) % TOPICS.size], image) }

/** Görsel arka planda çözülürse Robolectric yerel kitaplığı test dışı iş parçacığında yükleyip çöküyor. */
@Composable
fun InlineImages(content: @Composable () -> Unit) {
    CompositionLocalProvider(LocalImageDispatcher provides Dispatchers.Unconfined, content = content)
}
