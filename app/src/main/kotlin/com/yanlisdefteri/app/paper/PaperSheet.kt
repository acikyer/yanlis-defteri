package com.yanlisdefteri.app.paper

import com.yanlisdefteri.core.model.Subject
import com.yanlisdefteri.core.sheet.SheetOptions
import com.yanlisdefteri.core.sheet.SheetQuestion
import com.yanlisdefteri.core.text.TurkishText

internal fun PaperRequest.sheetQuestions(): List<SheetQuestion> =
    items.mapIndexed { index, (question, size) ->
        SheetQuestion(
            id = question.id,
            pixelWidth = question.widthPx,
            pixelHeight = question.heightPx,
            textHeightPx = question.textHeightPx,
            number = index + 1,
            size = size,
            caption = question.source,
            qr = settings.showQrCode,
        )
    }

internal fun PaperRequest.sheetOptions(): SheetOptions =
    SheetOptions(
        layout = settings.layout,
        marginMm = settings.marginMm.toDouble(),
        gapMm = settings.gapMm.toDouble(),
        title = title.takeIf { settings.showTitle },
        date = date.takeIf { settings.showDate },
        subject = subjectLine().takeIf { settings.showSubject },
        nameField = settings.showName,
        logo = settings.showLogo && settings.logo != null,
        pageNumbers = settings.showPageNumber,
        captions = settings.showSource,
    )

// Basılan başlığın zaten andığı ders ikinci kez yazılmaz.
private fun PaperRequest.subjectLine(): String? {
    val heading = if (settings.showTitle) " ${TurkishText.matchKey(title)}" else ""

    fun named(subject: Subject) =
        listOf(subject.displayName, subject.mediumName, subject.shortName)
            .any { " ${TurkishText.matchKey(it)}" in heading }

    return items
        .mapNotNull { it.question.subject }
        .distinct()
        .filterNot(::named)
        .joinToString(", ") { it.mediumName }
        .ifEmpty { null }
}
