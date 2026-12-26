package com.yanlisdefteri.app.paper.export

import com.yanlisdefteri.app.paper.PaperRequest
import com.yanlisdefteri.app.paper.draw.PAPER_DATE

private const val MAX_TITLE_BYTES = 150
private const val ILLEGAL = "\\/:*?\"<>|"
internal const val PDF_EXTENSION = ".pdf"

/** "<başlık> <gg.aa.yyyy>.pdf"; dosya sisteminin kabul etmediği karakterler değiştirilir. */
internal fun paperDisplayName(request: PaperRequest): String {
    val cleaned =
        request.title
            .map { if (it in ILLEGAL || it.isISOControl()) '-' else it }
            .joinToString("")
            .trim()
            .trimStart('.')
    var title = cleaned
    while (title.toByteArray().size > MAX_TITLE_BYTES) title = title.substring(0, title.offsetByCodePoints(title.length, -1))
    val date = PAPER_DATE.format(request.date)
    return "${title.trim()} $date".trim() + PDF_EXTENSION
}
