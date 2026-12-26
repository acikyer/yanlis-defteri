package com.yanlisdefteri.app.paper

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import java.io.File
import java.time.LocalDate
import kotlin.random.Random

/** Kodla üretilen soru görselleri ve elle yazılmış sayfa yerleşimleri. */
object PaperFixtures {
    val DATE: LocalDate = LocalDate.of(2026, 12, 25)

    private const val MARGIN = 12f
    private const val GAP = 8f
    private const val COLUMN = (A4_WIDTH_MM - 2 * MARGIN - GAP) / 2
    private const val NUMBER_WIDTH = 7f
    private const val ROWS = 3
    private const val ROW_HEIGHT = 82f
    private const val TOP = 30f

    /** Gürültülü zeminli, yazılı ve isteğe bağlı renkli şekilli soru fotoğrafı. */
    fun questionImage(
        file: File,
        seed: Int,
        colored: Boolean,
        width: Int = 1500,
        height: Int = 1200,
        noise: Int = 12,
    ): File {
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        canvas.drawColor(Color.WHITE)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        paint.color = Color.rgb(25, 25, 25)
        paint.textSize = width / 30f
        val unit = paint.textSize * 1.5f
        var y = unit
        listOf(
            "Aşağıdaki tabloda Ali'nin ihtiyacı olan ürünlerin",
            "fiyatları lira cinsinden verilmiştir. Öğrenci, şişe,",
            "çanta ve ığdır sözcüklerini İKİ kez yazmıştır.",
            "Buna göre kumbaradaki para en az kaç liradır?",
        ).forEach {
            canvas.drawText(it, unit / 2, y, paint)
            y += unit
        }
        if (colored) drawFigure(canvas, paint, width, y) else drawTable(canvas, paint, width, y)
        paint.color = Color.rgb(25, 25, 25)
        paint.typeface = Typeface.DEFAULT_BOLD
        listOf("A) ${seed + 140}", "B) ${seed + 150}", "C) ${seed + 160}", "D) ${seed + 170}").forEachIndexed { index, text ->
            canvas.drawText(text, unit / 2 + index * width / 4f, height - unit / 2, paint)
        }
        addNoise(bitmap, seed, noise)
        file.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
        bitmap.recycle()
        return file
    }

    private fun drawFigure(
        canvas: Canvas,
        paint: Paint,
        width: Int,
        top: Float,
    ) {
        val colors = listOf(Color.rgb(200, 40, 60), Color.rgb(30, 100, 200), Color.rgb(230, 190, 60))
        colors.forEachIndexed { index, color ->
            paint.color = color
            val left = width * (0.1f + index * 0.3f)
            canvas.drawCircle(left + width * 0.1f, top + width * 0.12f, width * 0.1f, paint)
        }
    }

    private fun drawTable(
        canvas: Canvas,
        paint: Paint,
        width: Int,
        top: Float,
    ) {
        paint.strokeWidth = 2f
        val left = width * 0.2f
        val right = width * 0.8f
        val row = paint.textSize * 1.8f
        for (index in 0..4) canvas.drawLine(left, top + index * row, right, top + index * row, paint)
        listOf(left, width * 0.5f, right).forEach { canvas.drawLine(it, top, it, top + 4 * row, paint) }
        listOf("Kalem", "Defter", "Çanta", "Silgi").forEachIndexed { index, name ->
            canvas.drawText(name, left + row, top + index * row + row * 0.7f, paint)
            canvas.drawText("${index + 2}x + ${index * 10}", width * 0.55f, top + index * row + row * 0.7f, paint)
        }
    }

    private fun addNoise(
        bitmap: Bitmap,
        seed: Int,
        noise: Int,
    ) {
        val random = Random(seed)
        val pixels = IntArray(bitmap.width * bitmap.height)
        bitmap.getPixels(pixels, 0, bitmap.width, 0, 0, bitmap.width, bitmap.height)
        for (index in pixels.indices) {
            val shift = -random.nextInt(noise)
            val color = pixels[index]
            pixels[index] =
                Color.rgb(
                    (Color.red(color) + shift).coerceAtLeast(0),
                    (Color.green(color) + shift).coerceAtLeast(0),
                    (Color.blue(color) + shift).coerceAtLeast(0),
                )
        }
        bitmap.setPixels(pixels, 0, bitmap.width, 0, 0, bitmap.width, bitmap.height)
    }

    fun logoImage(file: File): File {
        val bitmap = Bitmap.createBitmap(300, 300, Bitmap.Config.ARGB_8888)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(20, 90, 160) }
        Canvas(bitmap).drawCircle(150f, 150f, 140f, paint)
        file.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
        bitmap.recycle()
        return file
    }

    fun request(
        images: List<File>,
        settings: PaperSettings = PaperSettings(),
        title: String = "Matematik yanlışları",
    ): PaperRequest =
        PaperRequest(
            items =
                images.mapIndexed { index, image ->
                    val question =
                        PaperQuestion(
                            id = 1000L + index,
                            subjectName = "Matematik",
                            topicName = "Olasılık",
                            source = "HiperZeka Matematik, Doğrusal Denklemler, Yeni Nesil Test ${index + 1}, sayfa 176",
                            image = image,
                            widthPx = 1500,
                            heightPx = 1200,
                            lowQuality = false,
                        )
                    PaperItem(question, PaperScale.NORMAL)
                },
            settings = settings,
            title = title,
            date = DATE,
        )

    /** İki sütun, sütun başına üç soru; [solution] çizgileri, [cut] kesme çizgileri ekler. */
    fun twoColumns(
        solution: Boolean = false,
        cut: Boolean = false,
    ): PaperLayoutEngine =
        PaperLayoutEngine { request ->
            request.items.indices.chunked(ROWS * 2).map { page(it, solution, cut) }
        }

    private fun page(
        indices: List<Int>,
        solution: Boolean,
        cut: Boolean,
    ): LaidOutPage {
        val questions = indices.mapIndexed { slot, index -> place(index, slot, solution) }
        val middle = A4_WIDTH_MM / 2
        val rows = (1 until ROWS).map { TOP + it * ROW_HEIGHT - 2f }
        val lines =
            rows.map { MmLine(MARGIN, it, A4_WIDTH_MM - MARGIN, it) } + MmLine(middle, TOP, middle, TOP + ROWS * ROW_HEIGHT - 4f)
        return LaidOutPage(
            questions = questions,
            header = MmRect(MARGIN, MARGIN, A4_WIDTH_MM - 2 * MARGIN, 12f),
            footer = MmRect(MARGIN, A4_HEIGHT_MM - MARGIN - 5f, A4_WIDTH_MM - 2 * MARGIN, 5f),
            separators = if (cut) emptyList() else lines,
            cutLines = if (cut) lines else emptyList(),
        )
    }

    private fun place(
        index: Int,
        slot: Int,
        solution: Boolean,
    ): PlacedQuestion {
        val left = MARGIN + (slot / ROWS) * (COLUMN + GAP)
        val top = TOP + (slot % ROWS) * ROW_HEIGHT
        val width = COLUMN - NUMBER_WIDTH
        val imageHeight = if (solution) 44f else width * 0.8f
        val below = top + imageHeight + 1f
        return PlacedQuestion(
            index = index,
            number = MmRect(left, top, NUMBER_WIDTH, 5f),
            image = MmRect(left + NUMBER_WIDTH, top, width, imageHeight),
            source = MmRect(left + NUMBER_WIDTH, below, width - 16f, 4f),
            qrCode = MmRect(left + COLUMN - 14f, below, 14f, 14f),
            solutionLines =
                if (solution) {
                    (0..2).map { MmLine(left, below + 17f + it * 6f, left + COLUMN, below + 17f + it * 6f) }
                } else {
                    emptyList()
                },
        )
    }
}
