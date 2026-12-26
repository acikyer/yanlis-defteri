package com.yanlisdefteri.app.paper

import com.google.zxing.BinaryBitmap
import com.google.zxing.DecodeHintType
import com.google.zxing.RGBLuminanceSource
import com.google.zxing.common.HybridBinarizer
import com.google.zxing.qrcode.QRCodeReader
import com.yanlisdefteri.app.testing.SyntheticQuestion
import com.yanlisdefteri.app.testing.TestNotebook
import com.yanlisdefteri.app.testing.testClock
import com.yanlisdefteri.app.ui.paper.MainDispatcherRule
import com.yanlisdefteri.app.ui.paper.PreviewContent
import com.yanlisdefteri.app.ui.paper.PreviewViewModel
import com.yanlisdefteri.app.ui.paper.paperDependencies
import com.yanlisdefteri.core.curriculum.CurriculumParser
import com.yanlisdefteri.core.model.Subject
import com.yanlisdefteri.core.qr.QrPayload
import com.yanlisdefteri.core.qr.QrScan
import com.yanlisdefteri.core.sheet.SheetLayout
import com.yanlisdefteri.data.book.BookSave
import com.yanlisdefteri.data.question.AiTags
import com.yanlisdefteri.data.question.Change
import com.yanlisdefteri.data.question.QuestionPatch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import kotlin.math.roundToInt

private const val COUNT = 15
private const val PIXELS_PER_POINT = 8
private const val QUIET_POINTS = 6f
private const val PAGE_WIDTH_PT = 595.3f
private const val PAGE_HEIGHT_PT = 841.9f

private class Box(
    val left: Float,
    val bottom: Float,
    val width: Float,
    val height: Float,
)

/** Gerçek veri katmanından PDF'e kadar; karekodlar sayfa içeriğinden yeniden çizilip okunur. */
@RunWith(RobolectricTestRunner::class)
class PaperIntegrationTest {
    @get:Rule
    val main = MainDispatcherRule()

    private val notebook = TestNotebook()
    private val data = notebook.data
    private val dependencies =
        paperDependencies(data, notebook.context, testClock, flowOf(CurriculumParser.bundled()))

    // Her görselin boyutu ayrıdır; PDF'teki görselin hangi soru olduğu boyutundan bilinir.
    private val images = List(COUNT) { SyntheticQuestion("Soru ${it + 1}", width = 900 + it * 8, height = 450 + it * 20) }

    private fun save(): List<String> =
        runBlocking {
            val ids = notebook.save(images, AiTags(subject = Subject.MATH, topicId = "mat.carpanlar-ve-katlar"))
            val book = (data.books.add("Deneme Kitabı", Subject.MATH) as BookSave.Saved).book
            ids.forEachIndexed { index, id ->
                val patch = QuestionPatch(bookId = Change(book.id), testName = Change("Test 3"), questionNo = Change(index + 1))
                data.questions.update(listOf(id), patch)
            }
            ids
        }

    private fun print(ids: List<String>): PaperPdf =
        runBlocking {
            val model = PreviewViewModel(dependencies, ids)
            val content = model.state.first { it.content !is PreviewContent.Making }.content
            (content as PreviewContent.Ready).pdf
        }

    @Test
    fun everyLayoutPrintsSavedQuestionsInOrderWithReadableCodes() {
        val ids = save()
        val requested = ids.reversed()
        SheetLayout.entries.forEach { layout ->
            runBlocking { dependencies.settingsStore.setLayout(layout) }

            val pdf = print(requested)
            val reading = PdfReading(pdf.file)
            val pages = reading.dictionaries("/Type /Page ")
            val texts = reading.pageTexts()

            assertEquals("Matematik yanlışları 25.12.2026.pdf", pdf.displayName)
            assertEquals(pdf.pageCount, pages.size)
            assertTrue("$layout", pdf.pageCount > 1)
            assertTrue(texts.all { "Matematik yanlışları" in it })
            val numbers = texts.flatten().filter { Regex("\\d+\\.").matches(it) }
            assertEquals(List(COUNT) { "${it + 1}." }, numbers)
            assertTrue(texts.flatten().any { it.startsWith("Deneme Kitabı, Test 3, soru $COUNT") })
            val printed = pages.flatMap { checkPage(reading, it, requested, ids) }
            assertEquals("$layout", requested, printed)
        }
    }

    /** Sayfadaki her görsel ve karekodu birlikte ve kâğıdın içindedir; okunan kimlikleri döner. */
    private fun checkPage(
        reading: PdfReading,
        page: String,
        requested: List<String>,
        saved: List<String>,
    ): List<String> {
        val content = String(reading.inflated(reading.reference(page, "/Contents")), Charsets.US_ASCII)
        val drawn = Regex("q (\\S+) 0 0 (\\S+) (\\S+) (\\S+) cm /Im(\\d+) Do Q").findAll(content).toList()
        val codes = Regex("q 0 g\n((?:[^\n]+ re\n)+)f Q").findAll(content).map { boxes(it.groupValues[1]) }.toList()
        assertEquals(drawn.size, codes.size)
        return drawn.zip(codes).map { (image, code) ->
            val (width, height) =
                image.groupValues
                    .drop(1)
                    .take(2)
                    .map { it.toFloat() }
            val (left, bottom) =
                image.groupValues
                    .drop(3)
                    .take(2)
                    .map { it.toFloat() }
            assertTrue(left > 0 && bottom > 0 && left + width < PAGE_WIDTH_PT && bottom + height < PAGE_HEIGHT_PT)
            val clear = code.all { it.bottom + it.height <= bottom || it.left >= left + width }
            assertTrue("Karekod görselin altında ya da sağında", clear)
            val id = decode(code)
            val dictionary = reading.objects.getValue(image.groupValues[5].toInt())
            val expected = images[saved.indexOf(id)]
            assertTrue(id in requested)
            assertTrue(dictionary, "/Width ${expected.width} /Height ${expected.height} " in dictionary)
            id
        }
    }

    private fun boxes(path: String): List<Box> =
        path.trim().lines().map { line ->
            val numbers = line.split(' ').take(4).map { it.toFloat() }
            Box(numbers[0], numbers[1], numbers[2], numbers[3])
        }

    private fun decode(code: List<Box>): String {
        val left = code.minOf { it.left } - QUIET_POINTS
        val top = code.maxOf { it.bottom + it.height } + QUIET_POINTS
        val width = ((code.maxOf { it.left + it.width } + QUIET_POINTS - left) * PIXELS_PER_POINT).roundToInt()
        val height = ((top - code.minOf { it.bottom } + QUIET_POINTS) * PIXELS_PER_POINT).roundToInt()
        val pixels = IntArray(width * height) { -1 }
        code.forEach { box ->
            val columns =
                ((box.left - left) * PIXELS_PER_POINT).roundToInt() until
                    ((box.left + box.width - left) * PIXELS_PER_POINT).roundToInt()
            val rows =
                ((top - box.bottom - box.height) * PIXELS_PER_POINT).roundToInt() until
                    ((top - box.bottom) * PIXELS_PER_POINT).roundToInt()
            for (y in rows) for (x in columns) pixels[y * width + x] = 0xFF shl 24
        }
        val bitmap = BinaryBitmap(HybridBinarizer(RGBLuminanceSource(width, height, pixels)))
        val text = QRCodeReader().decode(bitmap, mapOf(DecodeHintType.PURE_BARCODE to false)).text
        return (QrPayload.decode(text) as QrScan.Question).questionId
    }

    @Test
    fun onlySavedQuestionsAreLoadedInTheAskedOrder() =
        runBlocking {
            val ids = save()
            val draft = notebook.save(listOf(images.first()), saved = false).single()

            val found = dependencies.questions.byIds(listOf(ids[2], "yok", draft, ids[0]))

            assertEquals(listOf(ids[2], ids[0]), found.map { it.id })
            assertEquals("Çarpanlar ve Katlar", found.first().title)
            assertEquals("Deneme Kitabı, Test 3, soru 3", found.first().source)
        }
}
