package com.yanlisdefteri.app.paper

import com.yanlisdefteri.app.paper.image.PaperImageException
import com.yanlisdefteri.core.sheet.SheetLayoutEngine
import com.yanlisdefteri.core.sheet.SheetOptions
import com.yanlisdefteri.core.sheet.SheetQuestion
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.io.File
import java.io.IOException
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger

@RunWith(RobolectricTestRunner::class)
class PaperPdfMakerTest {
    @get:Rule
    val folder = TemporaryFolder()

    private fun cacheFiles(cache: File): List<String> = File(cache, "shared/paper").list().orEmpty().toList()

    @Test
    fun laterPaperWithTheSameNameDoesNotOverwriteTheEarlier() =
        runBlocking {
            val cache = folder.newFolder()
            val questions = images(folder.root, 2)
            val first = maker(cache).make(PaperFixtures.request(questions.take(1)))
            val before = first.file.readBytes()

            val second = maker(cache).make(PaperFixtures.request(questions))

            assertEquals(first.displayName, second.displayName)
            assertEquals(second.displayName, second.file.name)
            assertArrayEquals(before, first.file.readBytes())
        }

    @Test
    fun prunesOnlyDayOldGenerationsAndLeftovers() =
        runBlocking {
            val cache = folder.newFolder()
            val directory = File(cache, "shared/paper")
            val old = System.currentTimeMillis() - TimeUnit.HOURS.toMillis(25)
            val stale = File(directory, "paper-1/eski.pdf")
            val leftover = File(directory, "paper-2.part")
            val recent = File(directory, "paper-3/paper.part")
            listOf(stale, leftover, recent).forEach {
                it.parentFile?.mkdirs()
                it.writeText("x")
            }
            listOf(stale, stale.parentFile, leftover).forEach { it?.setLastModified(old) }

            maker(cache).make(PaperFixtures.request(images(folder.root, 1)))

            assertEquals(listOf(false, false, true), listOf(stale, leftover, recent).map { it.exists() })
        }

    @Test
    fun outOfMemoryBecomesAnErrorTheScreenCanShow() {
        val layout = { _: List<SheetQuestion>, _: SheetOptions -> throw OutOfMemoryError("test") }
        val request = PaperFixtures.request(images(folder.root, 1))

        assertThrows(IOException::class.java) { runBlocking { maker(folder.newFolder(), layout).make(request) } }
    }

    @Test
    fun creationDateIsPlainAscii() =
        runBlocking {
            val pdf = maker(folder.newFolder()).make(PaperFixtures.request(images(folder.root, 1)))

            assertTrue("/CreationDate (D:20261225000000)" in PdfReading(pdf.file).text)
        }

    @Test
    fun makesA4PagesWithExactCrossReference() =
        runBlocking {
            val request = PaperFixtures.request(images(folder.root, 11))
            val pdf = maker(folder.newFolder()).make(request)
            val reading = PdfReading(pdf.file)

            assertEquals(2, pdf.pageCount)
            assertEquals("Matematik yanlışları 25.12.2026.pdf", pdf.displayName)
            assertEquals(pdf.displayName, pdf.file.name)
            assertEquals(pdf.file.length(), pdf.sizeBytes)
            assertEquals(2, reading.dictionaries("/Type /Page ").size)
            assertTrue(reading.dictionaries("/Type /Page ").all { "/MediaBox [0 0 595.276 841.89]" in it })
            val start =
                reading.text
                    .substringAfterLast("startxref\n")
                    .substringBefore('\n')
                    .toInt()
            val table = reading.text.substring(start).lines()
            assertEquals("xref", table[0])
            val count = table[1].substringAfter(' ').toInt()
            (1 until count).forEach { id ->
                val offset = table[2 + id].substring(0, 10).toInt()
                assertTrue(reading.text.startsWith("$id 0 obj\n", offset))
            }
        }

    @Test
    fun writesTurkishTextAsRealText() =
        runBlocking {
            val title = "Ğğıİ Şşç Öö Üü Ââ yanlışları"
            val pdf = maker(folder.newFolder()).make(PaperFixtures.request(images(folder.root, 2), title = title))
            val reading = PdfReading(pdf.file)
            val texts = reading.pageTexts().single()

            assertTrue(title in texts)
            assertTrue(texts.any { it.startsWith("Ad soyad: __") })
            assertTrue("25.12.2026" in texts)
            assertTrue(texts.containsAll(listOf("1.", "2.", "1 / 1")))
            // Kaynak sığmayınca kitap adı kısalır, test adı ve soru numarası kalır.
            assertTrue(texts.any { it.startsWith("HiperZeka") && it.endsWith("…, Yeni Nesil Deneme Testi 1, soru 176") })
            val expected = "\uFEFF$title".toByteArray(Charsets.UTF_16BE).joinToString("") { "%02X".format(it) }
            assertTrue("/Title <$expected>" in reading.text)
        }

    @Test
    fun honoursHiddenFieldsAndShortensLongTitle() =
        runBlocking {
            val settings =
                PaperSettings(
                    showDate = false,
                    showName = false,
                    showPageNumber = false,
                    showSource = false,
                    showQrCode = false,
                    showSubject = false,
                )
            val title = "Çok uzun başlık ".repeat(30)
            val pdf = maker(folder.newFolder()).make(PaperFixtures.request(images(folder.root, 1), settings, title))
            val texts = PdfReading(pdf.file).pageTexts().single()

            assertEquals(2, texts.size)
            assertEquals("1.", texts[1])
            assertTrue(texts[0].startsWith("Çok uzun") && texts[0].endsWith("…"))
        }

    @Test
    fun sameRequestGivesSameBytes() =
        runBlocking {
            val request = PaperFixtures.request(images(folder.root, 2))
            val first = maker(folder.newFolder()).make(request).file.readBytes()
            val second = maker(folder.newFolder()).make(request).file.readBytes()

            assertArrayEquals(first, second)
        }

    @Test
    fun twentyNoisyQuestionsStayUnderTenMegabytes() =
        runBlocking {
            // Zemin gürültüsü beyazlatma eşiğinin altına da insin diye yüksek tutulur.
            val noisy =
                (0 until 20).map {
                    PaperFixtures.questionImage(folder.newFile(), seed = it, colored = it % 3 == 0, noise = 40)
                }
            val pdf = maker(folder.newFolder()).make(PaperFixtures.request(noisy))
            println("20 soruluk PDF: ${pdf.sizeBytes} bayt, ${pdf.pageCount} sayfa")

            assertEquals(3, pdf.pageCount)
            assertTrue(pdf.sizeBytes <= 10_000_000)
        }

    @Test
    fun replacesIllegalCharactersInName() =
        runBlocking {
            val request = PaperFixtures.request(images(folder.root, 1), title = "../Kesir: 1/2? \"a\"")
            val pdf = maker(folder.newFolder()).make(request)

            assertEquals("Kesir 1 2 a 25.12.2026.pdf", pdf.displayName)
        }

    @Test
    fun corruptOrMissingImageFailsAndLeavesNothing() {
        val good = images(folder.root, 1).single()
        val truncated = folder.newFile("truncated.png").apply { writeBytes(good.readBytes().copyOf(good.length().toInt() / 2)) }
        val garbage = folder.newFile("garbage.png").apply { writeText("bu bir görsel değil") }
        listOf(truncated, garbage, File(folder.root, "missing.png")).forEach { broken ->
            val cache = folder.newFolder()
            val error =
                assertThrows(PaperImageException::class.java) {
                    runBlocking { maker(cache).make(PaperFixtures.request(listOf(good, broken))) }
                }

            assertEquals("q-1001", error.questionId)
            assertEquals(emptyList<String>(), cacheFiles(cache))
        }
    }

    @Test
    fun cancellationRemovesTemporaryFile() =
        runBlocking {
            val cache = folder.newFolder()
            val reached = CountDownLatch(1)
            val proceed = CountDownLatch(1)
            val layout = { questions: List<SheetQuestion>, options: SheetOptions ->
                val plan = SheetLayoutEngine.layout(questions, options)
                reached.countDown()
                proceed.await(10, TimeUnit.SECONDS)
                plan
            }
            val request = PaperFixtures.request(images(folder.root, 2))
            var failure: Throwable? = null
            val job =
                launch(Dispatchers.Default) {
                    try {
                        maker(cache, layout).make(request)
                    } catch (error: CancellationException) {
                        failure = error
                        throw error
                    }
                }
            assertTrue(reached.await(10, TimeUnit.SECONDS))
            job.cancel()
            proceed.countDown()
            job.join()

            assertTrue(failure is CancellationException)
            assertEquals(emptyList<String>(), cacheFiles(cache))
        }

    @Test
    fun concurrentRequestsRunOneAtATime() =
        runBlocking {
            val running = AtomicInteger()
            val peak = AtomicInteger()
            val layout = { questions: List<SheetQuestion>, options: SheetOptions ->
                peak.accumulateAndGet(running.incrementAndGet(), ::maxOf)
                Thread.sleep(150)
                running.decrementAndGet()
                SheetLayoutEngine.layout(questions, options)
            }
            val shared = maker(folder.newFolder(), layout)
            val request = PaperFixtures.request(images(folder.root, 1))

            val results = coroutineScope { List(3) { async(Dispatchers.Default) { shared.make(request) } }.awaitAll() }

            assertEquals(1, peak.get())
            assertEquals(1, results.map { it.sizeBytes }.distinct().size)
        }

    @Test
    fun subjectLineAppearsOnlyWhenTheTitleDoesNotNameTheSubject() =
        runBlocking {
            suspend fun texts(request: PaperRequest) =
                PdfReading(maker(folder.newFolder()).make(request).file).pageTexts().single()
            val image = images(folder.root, 1)

            assertTrue("Matematik" in texts(PaperFixtures.request(image, title = "Hafta sonu")))
            assertTrue("Matematik" !in texts(PaperFixtures.request(image)))
            val hidden = PaperSettings(showTitle = false, showSubject = false)
            val without = texts(PaperFixtures.request(image, hidden, "Hafta sonu"))
            assertTrue("Matematik" !in without && "Hafta sonu" !in without)
        }

    @Test
    fun softPrintIsReportedPerQuestion() =
        runBlocking {
            val request = PaperFixtures.request(images(folder.root, 2))
            val small = request.items[1].question.copy(widthPx = 300, heightPx = 240, textHeightPx = 0.0)
            val items = listOf(request.items[0], request.items[1].copy(question = small))

            val pdf = maker(folder.newFolder()).make(request.copy(items = items))

            assertEquals(setOf("q-1001"), pdf.softQuestionIds)
        }

    @Test
    fun shrunkQuestionsAreCounted() =
        runBlocking {
            val request = PaperFixtures.request(images(folder.root, 2))
            val huge = request.items[1].question.copy(textHeightPx = 5.0)
            val items = listOf(request.items[0], request.items[1].copy(question = huge))

            val pdf = maker(folder.newFolder()).make(request.copy(items = items))

            assertEquals(1, pdf.shrunkCount)
            assertEquals(0, maker(folder.newFolder()).make(request).shrunkCount)
        }
}
