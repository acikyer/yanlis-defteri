package com.yanlisdefteri.app.paper.pdf

import java.io.OutputStream

private const val MEDIA_BOX = "[0 0 595.276 841.89]"
private const val REGULAR_STEM = 80
private const val BOLD_STEM = 140

data class PdfInfo(
    val title: String,
    /** PDF tarih biçimi: D:yyyyMMddHHmmss. */
    val creationDate: String,
)

/** A4 sayfalı PDF; görüntüler ve sayfalar eklendikçe akışa yazılır. */
class PdfDocument(
    output: OutputStream,
    regularFont: ByteArray,
    boldFont: ByteArray,
    private val info: PdfInfo,
) {
    private val writer = PdfObjectWriter(output)
    private val catalogId = writer.reserve()
    private val pagesId = writer.reserve()
    private val pageIds = mutableListOf<Int>()

    val regular = PdfFont(regularFont, "LiberationSans", "F1", REGULAR_STEM, writer.reserve())
    val bold = PdfFont(boldFont, "LiberationSans-Bold", "F2", BOLD_STEM, writer.reserve())

    val pageCount: Int get() = pageIds.size

    fun addImage(image: PdfImage): Int {
        val id = writer.reserve()
        writer.writeStream(id, image.dictionary(), image.data)
        return id
    }

    fun addPage(canvas: PageCanvas) {
        val contentId = writer.reserve()
        val pageId = writer.reserve()
        writer.writeStream(contentId, "/Filter /FlateDecode", deflate(canvas.bytes()))
        val xObjects = canvas.imageIds.joinToString(" ") { "/Im$it $it 0 R" }
        val fonts = listOf(regular, bold).joinToString(" ") { "/${it.resourceName} ${it.objectId} 0 R" }
        writer.writeObject(
            pageId,
            "<< /Type /Page /Parent $pagesId 0 R /MediaBox $MEDIA_BOX /Contents $contentId 0 R " +
                "/Resources << /Font << $fonts >> /XObject << $xObjects >> >> >>",
        )
        pageIds.add(pageId)
    }

    fun finish() {
        regular.writeTo(writer)
        bold.writeTo(writer)
        val kids = pageIds.joinToString(" ") { "$it 0 R" }
        writer.writeObject(pagesId, "<< /Type /Pages /Kids [$kids] /Count ${pageIds.size} >>")
        writer.writeObject(catalogId, "<< /Type /Catalog /Pages $pagesId 0 R >>")
        val infoId = writer.reserve()
        writer.writeObject(
            infoId,
            "<< /Title ${pdfTextString(info.title)} /CreationDate ${pdfTextString(info.creationDate)} >>",
        )
        writer.finish(catalogId, infoId)
    }
}
