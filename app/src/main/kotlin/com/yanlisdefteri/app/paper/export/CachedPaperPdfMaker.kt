package com.yanlisdefteri.app.paper.export

import com.yanlisdefteri.app.paper.LaidOutPage
import com.yanlisdefteri.app.paper.PaperLayoutEngine
import com.yanlisdefteri.app.paper.PaperPdf
import com.yanlisdefteri.app.paper.PaperPdfMaker
import com.yanlisdefteri.app.paper.PaperRequest
import com.yanlisdefteri.app.paper.draw.PaperPageDrawer
import com.yanlisdefteri.app.paper.pdf.PdfDocument
import com.yanlisdefteri.app.paper.pdf.PdfInfo
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.time.format.DateTimeFormatter

/** FileProvider yalnız bu alt klasörü paylaşır (res/xml/file_paths.xml). */
internal const val PDF_CACHE_DIR = "shared/paper"

private val PDF_DATE: DateTimeFormatter = DateTimeFormatter.ofPattern("'D:'yyyyMMdd'000000'")

class CachedPaperPdfMaker(
    private val layout: PaperLayoutEngine,
    private val cacheDir: File,
    private val dispatcher: CoroutineDispatcher,
    private val fonts: FontSource,
) : PaperPdfMaker {
    private val mutex = Mutex()

    override suspend fun make(request: PaperRequest): PaperPdf =
        mutex.withLock {
            withContext(dispatcher) {
                try {
                    write(request)
                } catch (error: OutOfMemoryError) {
                    // Arayüz yalnız istisnaları yakalar; "yeniden dene" durumu gösterilsin.
                    throw IOException("Bellek yetmedi, kâğıt hazırlanamadı", error)
                }
            }
        }

    private suspend fun write(request: PaperRequest): PaperPdf {
        val pages = layout.layOut(request)
        require(pages.isNotEmpty()) { "Basılacak sayfa yok" }
        val directory = File(cacheDir, PDF_CACHE_DIR)
        if (!directory.isDirectory && !directory.mkdirs()) throw IOException("PDF klasörü oluşturulamadı")
        pruneGenerations(directory, System.currentTimeMillis())
        val displayName = paperDisplayName(request)
        // Her üretim kendi klasörüne yazılır; önizlenen, paylaşılan ya da basılan dosyanın üstüne yazılmaz.
        val generation = Files.createTempDirectory(directory.toPath(), "paper-").toFile()
        val target = File(generation, displayName)
        val temporary = File(generation, "paper.part")
        var done = false
        try {
            render(request, pages, temporary)
            Files.move(temporary.toPath(), target.toPath(), StandardCopyOption.ATOMIC_MOVE)
            done = true
        } finally {
            if (!done) deleteTree(generation)
        }
        return PaperPdf(target, displayName, pages.size, target.length())
    }

    private suspend fun render(
        request: PaperRequest,
        pages: List<LaidOutPage>,
        file: File,
    ) {
        file.outputStream().buffered().use { output ->
            val info = PdfInfo(request.title, PDF_DATE.format(request.date))
            val document = PdfDocument(output, fonts.regular(), fonts.bold(), info)
            PaperPageDrawer(document, request).draw(pages)
            document.finish()
        }
    }
}
