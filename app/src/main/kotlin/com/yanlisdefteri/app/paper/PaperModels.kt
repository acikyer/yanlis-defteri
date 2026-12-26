package com.yanlisdefteri.app.paper

import java.io.File
import java.time.LocalDate

enum class PaperTemplate { TWO_COLUMNS, SOLUTION_SPACE, CUT_CARDS }

enum class PaperScale { SMALL, NORMAL, LARGE }

data class PaperSettings(
    val template: PaperTemplate = PaperTemplate.TWO_COLUMNS,
    /** null ise başlık sorulardan üretilir ("Matematik yanlışları"). */
    val customTitle: String? = null,
    val logo: File? = null,
    val showDate: Boolean = true,
    val showName: Boolean = true,
    val showPageNumber: Boolean = true,
    val showSource: Boolean = true,
    val showQrCode: Boolean = true,
    val gapMm: Int = DEFAULT_GAP_MM,
    val marginMm: Int = DEFAULT_MARGIN_MM,
) {
    companion object {
        const val DEFAULT_GAP_MM = 8
        const val DEFAULT_MARGIN_MM = 12
        val GAP_RANGE = 4..20
        val MARGIN_RANGE = 8..25
    }
}

data class PaperQuestion(
    val id: Long,
    val subjectName: String,
    val topicName: String?,
    /** Soru altına yazılan kitap, test, sayfa bilgisi; bilinmiyorsa boş. */
    val source: String,
    val image: File,
    val widthPx: Int,
    val heightPx: Int,
    val lowQuality: Boolean,
)

data class PaperEntry(
    val questionId: Long,
    val scale: PaperScale = PaperScale.NORMAL,
)

data class PaperItem(
    val question: PaperQuestion,
    val scale: PaperScale,
)

/** Bir PDF'i üretmek için gereken her şey; aynı istek aynı kâğıdı verir. */
data class PaperRequest(
    val items: List<PaperItem>,
    val settings: PaperSettings,
    val title: String,
    val date: LocalDate,
)
