package com.yanlisdefteri.app.paper.export

import com.yanlisdefteri.app.paper.PaperPdf
import com.yanlisdefteri.app.paper.PaperPdfMaker
import com.yanlisdefteri.app.paper.PaperRequest
import com.yanlisdefteri.app.paper.draw.PaperPageDrawer
import com.yanlisdefteri.app.paper.pdf.PdfDocument
import com.yanlisdefteri.app.paper.pdf.PdfInfo
import com.yanlisdefteri.app.paper.sheetOptions
import com.yanlisdefteri.app.paper.sheetQuestions
import com.yanlisdefteri.core.sheet.SheetFileName
import com.yanlisdefteri.core.sheet.SheetLayoutEngine
import com.yanlisdefteri.core.sheet.SheetOptions
import com.yanlisdefteri.core.sheet.SheetPage
import com.yanlisdefteri.core.sheet.SheetPlan
import com.yanlisdefteri.core.sheet.SheetQuestion
import com.yanlisdefteri.core.sheet.SheetWarning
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
private val SOFT = setOf(SheetWarning.LOW_DPI, SheetWarning.VERY_LOW_DPI)

class CachedPaperPdfMaker(
    private val cacheDir: File,
    private val dispatcher: CoroutineDispatcher,
    private val fonts: FontSource,
    private val layout: (List<SheetQuestion>, SheetOptions) -> SheetPlan = SheetLayoutEngine::layout,
) : PaperPdfMaker {
    private val mutex = Mutex()

    override suspend fun make(request: PaperRequest): PaperPdf =
        mutex.withLock {
            withContext(dispatcher) {
                memoryAsIo("Bellek yetmedi, kâğıt hazırlanamadı") { write(request) }
            }
        }

    private suspend fun write(request: PaperRequest): PaperPdf {
        val plan = layout(request.sheetQuestions(), request.sheetOptions())
        require(plan.pages.isNotEmpty()) { "Basılacak sayfa yok" }
        val directory = File(cacheDir, PDF_CACHE_DIR)
        if (!directory.isDirectory && !directory.mkdirs()) throw IOException("PDF klasörü oluşturulamadı")
        pruneGenerations(directory, System.currentTimeMillis())
        val displayName = SheetFileName.of(request.title, request.date)
        // Her üretim kendi klasörüne yazılır; önizlenen, paylaşılan ya da basılan dosyanın üstüne yazılmaz.
        val generation = Files.createTempDirectory(directory.toPath(), "paper-").toFile()
        val target = File(generation, displayName)
        val temporary = File(generation, "paper.part")
        var done = false
        try {
            render(request, plan.pages, temporary)
            Files.move(temporary.toPath(), target.toPath(), StandardCopyOption.ATOMIC_MOVE)
            done = true
        } finally {
            if (!done) deleteTree(generation)
        }
        val soft = plan.placements.filter { placed -> placed.warnings.any { it in SOFT } }
        return PaperPdf(
            file = target,
            displayName = displayName,
            pageCount = plan.pages.size,
            sizeBytes = target.length(),
            softQuestionIds = soft.map { it.questionId }.toSet(),
            shrunkCount = plan.placements.count { SheetWarning.SHRUNK_TO_FIT in it.warnings },
        )
    }

    private suspend fun render(
        request: PaperRequest,
        pages: List<SheetPage>,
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
