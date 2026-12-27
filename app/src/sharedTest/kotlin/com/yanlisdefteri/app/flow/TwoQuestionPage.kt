package com.yanlisdefteri.app.flow

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import java.io.File

private const val PAGE_WIDTH = 1600
private const val PAGE_HEIGHT = 2000
private const val LINE_GAP = 80f
private const val TEXT_SIZE = 44f
private const val FIRST_TOP = 240f
private const val SECOND_TOP = 1300f

private val FIRST =
    listOf(
        "1. Bir kırtasiyede kalemler onlu paketlerle satılmaktadır.",
        "Ece 4 paket kalem ve 12 litre süt parası kadar ödemiştir.",
        "Kumbarasında 250 lirası olan Ece'nin kaç lirası kalır?",
        "Buna göre aşağıdakilerden hangisi doğrudur?",
        "A) 120        B) 140        C) 160        D) 170",
    )

private val SECOND =
    listOf(
        "2. Dikdörtgen biçimindeki bahçenin kısa kenarı 24 metredir.",
        "Uzun kenar, kısa kenarın bir buçuk katı kadardır.",
        "Bahçenin çevresine üç sıra tel çekilecektir.",
        "Buna göre kaç metre tel gereklidir?",
        "A) 240        B) 300        C) 360        D) 420",
    )

private val THIRD =
    listOf(
        "3. Bir otobüs saatte 80 kilometre hızla yol almaktadır.",
        "Yolculuk sabah saat dokuzda başlamış, öğlen bir saat mola verilmiştir.",
        "Varılacak şehir 480 kilometre uzaktadır.",
        "Buna göre otobüs şehre saat kaçta ulaşır?",
        "A) 14.00      B) 15.00      C) 16.00      D) 17.00",
    )

/** Kodla çizilmiş, arası geniş boşluklu iki uydurma soru. */
internal fun twoQuestionPage(directory: File): File = page(directory, listOf(FIRST_TOP to FIRST, SECOND_TOP to SECOND))

/** Tek soruluk sayfa; [index] birbirinden farklı üç uydurma sorudan birini seçer. */
internal fun oneQuestionPage(
    directory: File,
    index: Int,
): File = page(directory, listOf(FIRST_TOP to listOf(FIRST, SECOND, THIRD)[index]))

private fun page(
    directory: File,
    questions: List<Pair<Float, List<String>>>,
): File {
    val bitmap = Bitmap.createBitmap(PAGE_WIDTH, PAGE_HEIGHT, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bitmap)
    canvas.drawColor(Color.rgb(242, 242, 240))
    val paint =
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK
            textSize = TEXT_SIZE
        }
    questions.forEach { (top, lines) ->
        lines.forEachIndexed { index, line -> canvas.drawText(line, 110f, top + index * LINE_GAP, paint) }
    }
    val file = File.createTempFile("soru-sayfasi", ".jpg", directory)
    file.outputStream().use { bitmap.compress(Bitmap.CompressFormat.JPEG, 95, it) }
    return file
}
