package com.yanlisdefteri.app.testing.samples

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint

/** Bizim uydurduğumuz sorular; hiçbir kitaptan alınmamıştır. */
class SampleQuestion(
    private val lines: List<String>,
    private val options: List<String>,
) {
    /** [width] genişliğinde çizer; yazı boyu genişlikle ölçeklenir. */
    fun draw(
        canvas: Canvas,
        left: Float,
        top: Float,
        width: Float,
    ) {
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        paint.color = Color.rgb(28, 28, 32)
        paint.textSize = width / 30f
        val step = paint.textSize * 1.55f
        var y = top + paint.textSize
        lines.forEach {
            canvas.drawText(it, left, y, paint)
            y += step
        }
        y += step / 2
        options.forEachIndexed { index, option ->
            canvas.drawText("${'A' + index}) $option", left + paint.textSize, y, paint)
            y += step
        }
    }
}

object SampleQuestions {
    val all =
        listOf(
            SampleQuestion(
                listOf(
                    "1. Duvara dayalı 10 m uzunluğundaki bir merdivenin",
                    "alt ucu duvardan 6 m uzaktadır.",
                    "Merdivenin üst ucu yerden kaç metre yüksektedir?",
                ),
                listOf("4", "6", "8", "9"),
            ),
            SampleQuestion(
                listOf(
                    "2. Bir torbada 3 kırmızı, 5 mavi ve 2 yeşil bilye vardır.",
                    "Torbadan rastgele çekilen bir bilyenin",
                    "mavi olma olasılığı kaçtır?",
                ),
                listOf("1/5", "3/10", "1/2", "4/5"),
            ),
            SampleQuestion(
                listOf("3. 2⁵ · 2³ işleminin sonucu aşağıdakilerden hangisidir?"),
                listOf("2⁸", "2¹⁵", "4⁸", "4¹⁵"),
            ),
        )
}
