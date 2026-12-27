package com.yanlisdefteri.app.ui.tagging

import android.net.Uri
import com.yanlisdefteri.app.processing.LabelProblem
import com.yanlisdefteri.core.model.Difficulty
import com.yanlisdefteri.core.model.MistakeReason
import com.yanlisdefteri.core.model.QuestionKind
import com.yanlisdefteri.core.model.Subject
import kotlinx.serialization.Serializable
import java.time.LocalDate

/** core.model.InfoField yalnız yapay zekâ alanlarını tutar; ekrandaki alanlar bundan fazladır. */
enum class InfoField { SUBJECT, TOPIC, TYPE, DIFFICULTY, BOOK, TEST, QUESTION_NUMBER, MISTAKE_REASON }

@Serializable
data class QuestionTags(
    val subject: Subject? = null,
    val topicId: String? = null,
    val type: QuestionKind? = null,
    val difficulty: Difficulty? = null,
    val bookId: String? = null,
    val test: String = "",
    val questionNumber: String = "",
    val mistakeReason: MistakeReason? = null,
)

sealed interface ReviewStatus {
    data class NextReview(
        val date: LocalDate,
    ) : ReviewStatus

    data object Learned : ReviewStatus
}

data class QuestionInfo(
    val imagePath: String? = null,
    val tags: QuestionTags = QuestionTags(),
    val needsReview: Set<InfoField> = emptySet(),
    val taggedByAi: Boolean = false,
    val labelPending: Boolean = false,
    /** Yalnız [labelPending] iken dolar. */
    val labelProblem: LabelProblem? = null,
    val reviewStatus: ReviewStatus? = null,
    val askTeacher: Boolean = false,
    /** Fotoğraf her değiştiğinde yol da değişmeli; küçük görsel yola göre yenilenir. */
    val solutionPath: String? = null,
    val lowQuality: Boolean = false,
    /** Kullanıcının henüz kaydetmediği soru; kitap ve test yalnız bunda hazır gelir. */
    val isNew: Boolean = false,
    /** Soru defterde, eşi de defterde ve henüz karar verilmedi. */
    val duplicateInNotebook: Boolean = false,
)

data class LastBookAndTest(
    val bookId: String?,
    val test: String,
)

sealed interface SolutionSource {
    data class CameraFile(
        val path: String,
    ) : SolutionSource

    data class Gallery(
        val uri: Uri,
    ) : SolutionSource
}
