package com.yanlisdefteri.app.ui.tagging

import android.net.Uri
import androidx.annotation.StringRes
import com.yanlisdefteri.app.R
import com.yanlisdefteri.core.model.Subject
import kotlinx.serialization.Serializable
import java.time.LocalDate

enum class QuestionType(
    @param:StringRes val labelRes: Int,
) {
    TEXT(R.string.tagging_type_text),
    FIGURE(R.string.tagging_type_figure),
    TABLE_OR_CHART(R.string.tagging_type_table),
    DAILY_LIFE(R.string.tagging_type_daily_life),
}

enum class Difficulty(
    @param:StringRes val labelRes: Int,
) {
    EASY(R.string.tagging_difficulty_easy),
    MEDIUM(R.string.tagging_difficulty_medium),
    HARD(R.string.tagging_difficulty_hard),
}

enum class TagField { SUBJECT, TOPIC, TYPE, DIFFICULTY, BOOK, TEST, QUESTION_NUMBER, MISTAKE_REASON }

@Serializable
data class QuestionTags(
    val subject: Subject? = null,
    val topicId: String? = null,
    val type: QuestionType? = null,
    val difficulty: Difficulty? = null,
    val bookId: Long? = null,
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
    val needsReview: Set<TagField> = emptySet(),
    val taggedByAi: Boolean = false,
    val labelPending: Boolean = false,
    val reviewStatus: ReviewStatus? = null,
    val askTeacher: Boolean = false,
    /** Fotoğraf her değiştiğinde yol da değişmeli; küçük görsel yola göre yenilenir. */
    val solutionPath: String? = null,
    val lowQuality: Boolean = false,
    /** Kullanıcının henüz kaydetmediği soru; kitap ve test yalnız bunda hazır gelir. */
    val isNew: Boolean = false,
)

data class LastBookAndTest(
    val bookId: Long?,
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
