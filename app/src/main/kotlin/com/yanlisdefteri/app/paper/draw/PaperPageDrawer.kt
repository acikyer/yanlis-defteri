package com.yanlisdefteri.app.paper.draw

import com.yanlisdefteri.app.paper.LaidOutPage
import com.yanlisdefteri.app.paper.MmRect
import com.yanlisdefteri.app.paper.PaperQuestion
import com.yanlisdefteri.app.paper.PaperRequest
import com.yanlisdefteri.app.paper.PlacedQuestion
import com.yanlisdefteri.app.paper.image.Checkpoint
import com.yanlisdefteri.app.paper.image.androidJpeg
import com.yanlisdefteri.app.paper.image.encodeForPrint
import com.yanlisdefteri.app.paper.image.imageSize
import com.yanlisdefteri.app.paper.image.loadForPrint
import com.yanlisdefteri.app.paper.pdf.PageCanvas
import com.yanlisdefteri.app.paper.pdf.PdfDocument
import com.yanlisdefteri.app.paper.pdf.TextStyle
import com.yanlisdefteri.app.paper.pdf.mmToPt
import com.yanlisdefteri.app.paper.pdf.ptToMm
import com.yanlisdefteri.app.scan.QuestionCode
import kotlinx.coroutines.ensureActive
import java.io.File
import kotlin.coroutines.CoroutineContext
import kotlin.coroutines.coroutineContext

private const val NUMBER_PT = 11f
private const val SOURCE_PT = 7.5f
private const val FOOTER_PT = 8f
private const val LINE_SHARE = 0.9f
private const val LOGO_PRINT_WIDTH_MM = 35f

/** Yerleşimi verilmiş sayfaları PDF'e çizer; görselleri teker teker açar. */
internal class PaperPageDrawer(
    private val document: PdfDocument,
    private val request: PaperRequest,
) {
    private val header = HeaderDrawer(document, request, request.settings.logo?.let(::embedLogo))

    suspend fun draw(pages: List<LaidOutPage>) {
        val context = coroutineContext
        pages.forEachIndexed { index, page ->
            document.addPage(render(page, "${index + 1} / ${pages.size}", context))
        }
    }

    private fun render(
        page: LaidOutPage,
        pageLabel: String,
        context: CoroutineContext,
    ): PageCanvas {
        val canvas = PageCanvas()
        page.header?.let { header.draw(canvas, it) }
        page.questions.forEach { placed ->
            context.ensureActive()
            drawQuestion(canvas, placed, context)
        }
        canvas.lines(page.separators, SEPARATOR)
        canvas.lines(page.cutLines, CUT_LINE)
        page.footer?.takeIf { request.settings.showPageNumber }?.let { drawFooter(canvas, it, pageLabel) }
        return canvas
    }

    private fun drawQuestion(
        canvas: PageCanvas,
        placed: PlacedQuestion,
        context: CoroutineContext,
    ) {
        val question = request.items[placed.index].question
        drawImage(canvas, question, placed.image) { context.ensureActive() }
        drawNumber(canvas, "${placed.index + 1}.", placed.number)
        val source = placed.source?.takeIf { request.settings.showSource }
        if (source != null) drawSource(canvas, question.source, source)
        val code = placed.qrCode?.takeIf { request.settings.showQrCode }
        if (code != null) canvas.qrCode(QuestionCode.encode(question.id), code)
        canvas.lines(placed.solutionLines, SOLUTION_LINE)
    }

    private fun drawImage(
        canvas: PageCanvas,
        question: PaperQuestion,
        rect: MmRect,
        checkpoint: Checkpoint,
    ) {
        val file = question.image
        val size = imageSize(file, question.id)
        val scale = minOf(rect.width / size.width, rect.height / size.height)
        val placed = MmRect(rect.left, rect.top, size.width * scale, size.height * scale)
        val image = encodeForPrint(loadForPrint(file, placed.width, question.id, checkpoint), androidJpeg, checkpoint)
        canvas.image(document.addImage(image), placed)
    }

    private fun drawNumber(
        canvas: PageCanvas,
        label: String,
        rect: MmRect,
    ) {
        val font = document.bold
        val start = minOf(NUMBER_PT, mmToPt(rect.height * LINE_SHARE))
        val size = fitSize(label, font, start, 0f, rect.width)
        canvas.text(TextStyle(font, size, INK), rect.left, rect.top + ptToMm(size * font.capHeightRatio), label)
    }

    private fun drawSource(
        canvas: PageCanvas,
        text: String,
        rect: MmRect,
    ) {
        val font = document.regular
        val size = minOf(SOURCE_PT, mmToPt(rect.height * LINE_SHARE))
        val baseline = rect.top + (rect.height + ptToMm(size * font.capHeightRatio)) / 2
        val lowest = rect.bottom - ptToMm(size * font.descentRatio)
        val shown = ellipsize(text.trim(), font, size, rect.width)
        canvas.text(TextStyle(font, size, MUTED), rect.left, minOf(baseline, lowest), shown)
    }

    private fun drawFooter(
        canvas: PageCanvas,
        rect: MmRect,
        label: String,
    ) {
        val font = document.regular
        val size = minOf(FOOTER_PT, mmToPt(rect.height * LINE_SHARE))
        val baseline = rect.bottom - ptToMm(size * font.descentRatio)
        canvas.text(TextStyle(font, size, MUTED), rect.right - font.widthMm(label, size), baseline, label)
    }

    private fun embedLogo(file: File): Logo {
        val image = encodeForPrint(loadForPrint(file, LOGO_PRINT_WIDTH_MM, null), androidJpeg)
        return Logo(document.addImage(image), image.width, image.height)
    }
}
