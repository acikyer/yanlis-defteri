package com.yanlisdefteri.app.paper.draw

import com.yanlisdefteri.app.paper.PaperRequest
import com.yanlisdefteri.app.paper.image.Checkpoint
import com.yanlisdefteri.app.paper.image.androidJpeg
import com.yanlisdefteri.app.paper.image.encodeForPrint
import com.yanlisdefteri.app.paper.image.imageSize
import com.yanlisdefteri.app.paper.image.loadForPrint
import com.yanlisdefteri.app.paper.pdf.PageCanvas
import com.yanlisdefteri.app.paper.pdf.PdfDocument
import com.yanlisdefteri.app.paper.pdf.TextStyle
import com.yanlisdefteri.app.paper.pdf.ptToMm
import com.yanlisdefteri.core.qr.QrPayload
import com.yanlisdefteri.core.sheet.LineKind
import com.yanlisdefteri.core.sheet.RectMm
import com.yanlisdefteri.core.sheet.SheetItem
import com.yanlisdefteri.core.sheet.SheetPage
import com.yanlisdefteri.core.sheet.TextAlign
import com.yanlisdefteri.core.sheet.TextKind
import kotlinx.coroutines.ensureActive
import java.io.File
import kotlin.coroutines.coroutineContext

// Bundan fazla küçülen yazı okunmaz; sonu kısaltılır.
private const val MIN_SHRINK = 0.75f

// Aynı yükseklikteki kutularda farklı puntoların taban çizgisi hizalı kalır.
private const val BASELINE_SHARE = 0.75
private const val NUMBER_INSET_MM = 0.3
private val MUTED_KINDS = setOf(TextKind.SUBJECT, TextKind.NAME_FIELD, TextKind.CAPTION, TextKind.PAGE_NUMBER)

/** core modülünün verdiği sayfa planını PDF'e çizer; görselleri teker teker açar. */
internal class PaperPageDrawer(
    private val document: PdfDocument,
    private val request: PaperRequest,
) {
    private val images = request.items.associate { it.question.id to it.question.image }
    private var logoId: Pair<Int, Pair<Int, Int>>? = null

    suspend fun draw(pages: List<SheetPage>) {
        val context = coroutineContext
        pages.forEach { page ->
            val canvas = PageCanvas()
            page.items.forEach { item ->
                context.ensureActive()
                draw(canvas, item) { context.ensureActive() }
            }
            val cards = page.items.filterIsInstance<SheetItem.CutBorder>().map { it.rect }
            cutLines(cards).forEach { canvas.line(it, CUT_LINE) }
            document.addPage(canvas)
        }
    }

    private fun draw(
        canvas: PageCanvas,
        item: SheetItem,
        checkpoint: Checkpoint,
    ) {
        when (item) {
            is SheetItem.Image -> image(canvas, item, checkpoint)
            is SheetItem.Text -> text(canvas, item)
            is SheetItem.Line -> canvas.line(item.rect, stroke(item.kind))
            is SheetItem.Qr -> canvas.qrCode(QrPayload.encode(item.questionId), item.rect)
            is SheetItem.Logo -> logo(canvas, item.rect)
            is SheetItem.CutBorder -> Unit
        }
    }

    private fun image(
        canvas: PageCanvas,
        item: SheetItem.Image,
        checkpoint: Checkpoint,
    ) {
        val file = images.getValue(item.questionId)
        val size = imageSize(file, item.questionId)
        val placed = fitted(item.rect, size.width, size.height)
        val raster = loadForPrint(file, placed.width.toFloat(), item.questionId, checkpoint)
        canvas.image(document.addImage(encodeForPrint(raster, androidJpeg, checkpoint)), placed)
    }

    private fun text(
        canvas: PageCanvas,
        item: SheetItem.Text,
    ) {
        val font = if (item.bold) document.bold else document.regular
        val width = item.rect.width.toFloat()
        val wanted = item.sizePt.toFloat()
        val size = fitSize(item.text, font, wanted, wanted * MIN_SHRINK, width)
        val shorten = if (item.kind == TextKind.CAPTION) ::ellipsizeSource else ::ellipsize
        val shown = shorten(item.text, font, size, width)
        val free = item.rect.width - font.widthMm(shown, size)
        val left =
            when (item.align) {
                TextAlign.LEFT -> item.rect.x
                TextAlign.CENTER -> item.rect.x + free / 2
                TextAlign.RIGHT -> item.rect.x + free
            }
        canvas.text(TextStyle(font, size, if (item.kind in MUTED_KINDS) MUTED else INK), left, baseline(item, size), shown)
    }

    private fun stroke(kind: LineKind) =
        when (kind) {
            LineKind.HEADER_RULE -> HEADER_RULE
            LineKind.SOLUTION -> SOLUTION_LINE
            LineKind.SEPARATOR -> SEPARATOR
        }

    // Soru numarasının tepesi görselin, yani sorunun ilk satırının tepesiyle hizalanır.
    private fun baseline(
        item: SheetItem.Text,
        sizePt: Float,
    ): Double =
        if (item.kind == TextKind.QUESTION_NUMBER) {
            item.rect.y + NUMBER_INSET_MM + ptToMm(sizePt * document.bold.capHeightRatio)
        } else {
            item.rect.y + item.rect.height * BASELINE_SHARE
        }

    private fun logo(
        canvas: PageCanvas,
        rect: RectMm,
    ) {
        val file = request.settings.logo ?: return
        val (objectId, size) = logoId ?: embed(file, rect).also { logoId = it }
        canvas.image(objectId, fitted(rect, size.first, size.second))
    }

    private fun embed(
        file: File,
        rect: RectMm,
    ): Pair<Int, Pair<Int, Int>> {
        val size = imageSize(file, null)
        val width = fitted(rect, size.width, size.height).width.toFloat()
        val image = encodeForPrint(loadForPrint(file, width, null), androidJpeg)
        return document.addImage(image) to (image.width to image.height)
    }

    /** En boy oranını koruyup kutunun sol üstüne yerleştirir. */
    private fun fitted(
        rect: RectMm,
        widthPx: Int,
        heightPx: Int,
    ): RectMm {
        val scale = minOf(rect.width / widthPx, rect.height / heightPx)
        return RectMm(rect.x, rect.y, widthPx * scale, heightPx * scale)
    }
}
