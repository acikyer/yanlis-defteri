package com.yanlisdefteri.core.sheet

import com.yanlisdefteri.core.model.Subject
import java.time.LocalDate
import java.time.format.DateTimeFormatter

object SheetFileName {
    private const val MAX_TITLE = 80
    private val date = DateTimeFormatter.ofPattern("dd.MM.yyyy")
    private val forbidden = Regex("[\\\\/:*?\"<>|\\p{Cc}\\p{Cf}]")
    private val spaces = Regex("\\s+")

    /** Tek ders varsa "Matematik yanlışları", karışıksa ya da ders yoksa "Yanlışlar". */
    fun defaultTitle(subjects: Collection<Subject?>): String {
        val single = subjects.toSet().singleOrNull()
        return if (single == null) "Yanlışlar" else "${single.mediumName} yanlışları"
    }

    fun of(
        subjects: Collection<Subject?>,
        on: LocalDate,
        extension: String = "pdf",
    ): String = of(defaultTitle(subjects), on, extension)

    fun of(
        title: String,
        on: LocalDate,
        extension: String = "pdf",
    ): String {
        val clean =
            title
                .replace(forbidden, " ")
                .replace(spaces, " ")
                .trim(' ', '.')
                .take(MAX_TITLE)
                // Vekil çiftinin yarısı kalırsa dosya adı bozuk karakterle biter.
                .dropLastWhile { it.isHighSurrogate() }
                .trimEnd(' ', '.')
                .ifEmpty { "Yanlışlar" }
        return "$clean ${date.format(on)}.$extension"
    }
}
