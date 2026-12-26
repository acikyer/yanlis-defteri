package com.yanlisdefteri.app.paper

import com.yanlisdefteri.core.model.Subject
import com.yanlisdefteri.core.sheet.QuestionSize
import com.yanlisdefteri.core.sheet.SheetLayout
import com.yanlisdefteri.core.sheet.SheetMetrics
import com.yanlisdefteri.data.settings.SheetPreferences
import java.io.File
import java.time.LocalDate
import kotlin.math.roundToInt

private val DEFAULTS = SheetPreferences()

data class PaperSettings(
    val layout: SheetLayout = DEFAULTS.layout,
    /** null ise başlık sorulardan üretilir ("Matematik yanlışları"). */
    val customTitle: String? = null,
    val logo: File? = null,
    val showTitle: Boolean = DEFAULTS.showTitle,
    val showLogo: Boolean = DEFAULTS.showLogo,
    val showSubject: Boolean = DEFAULTS.showSubject,
    val showDate: Boolean = DEFAULTS.showDate,
    val showName: Boolean = DEFAULTS.showName,
    val showPageNumber: Boolean = DEFAULTS.showPageNumbers,
    val showSource: Boolean = DEFAULTS.showCaptions,
    val showQrCode: Boolean = DEFAULTS.showQr,
    val gapMm: Int = DEFAULTS.gapMm.roundToInt(),
    val marginMm: Int = DEFAULTS.marginMm.roundToInt(),
) {
    companion object {
        val GAP_RANGE = SheetMetrics.MIN_GAP_MM.toInt()..SheetMetrics.MAX_GAP_MM.toInt()
        val MARGIN_RANGE = SheetMetrics.MIN_MARGIN_MM.toInt()..SheetMetrics.MAX_MARGIN_MM.toInt()
    }
}

data class PaperQuestion(
    val id: String,
    val subject: Subject?,
    val topicName: String?,
    /** Soru altına yazılan kitap, test, soru numarası; bilinmiyorsa boş. */
    val source: String,
    val image: File,
    val widthPx: Int,
    val heightPx: Int,
    /** Medyan harf yüksekliği; ölçülemediyse 0. */
    val textHeightPx: Double,
    val lowQuality: Boolean,
) {
    val title: String get() = questionTitle(topicName, subject)
}

/** Soruyu listede ve karekod sonucunda adlandıran yazı. */
fun questionTitle(
    topicName: String?,
    subject: Subject?,
): String = topicName ?: subject?.mediumName ?: "Soru"

data class PaperEntry(
    val questionId: String,
    val size: QuestionSize = QuestionSize.NORMAL,
)

data class PaperItem(
    val question: PaperQuestion,
    val size: QuestionSize,
)

/** Bir PDF'i üretmek için gereken her şey; aynı istek aynı kâğıdı verir. */
data class PaperRequest(
    val items: List<PaperItem>,
    val settings: PaperSettings,
    val title: String,
    val date: LocalDate,
)
