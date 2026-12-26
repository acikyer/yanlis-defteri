package com.yanlisdefteri.app.exam

import com.yanlisdefteri.core.model.Subject

enum class ExamError { STORE, SAVE }

sealed interface ExamUiState {
    data object Loading : ExamUiState

    data object LoadFailed : ExamUiState

    /** Yarım kayıt yok ya da kullanıcı çıktı: kurmaya dönülür. */
    data object Closed : ExamUiState

    data object AllDeleted : ExamUiState

    data object Saved : ExamUiState

    data class Solving(
        val subject: Subject,
        val questions: List<ExamQuestion>,
        val position: Int,
        val remainingSeconds: Long,
        val totalMinutes: Int,
        val error: ExamError? = null,
    ) : ExamUiState

    data class Marking(
        val questions: List<ExamQuestion>,
        val marks: Map<Long, Boolean>,
        val timeUp: Boolean,
        val saving: Boolean = false,
        val recorded: Boolean = false,
        val error: ExamError? = null,
        /** Sıfırdan büyükse "kaydet" işaretsiz soru varken basılmıştır; her basışta artar. */
        val blockedAttempts: Int = 0,
    ) : ExamUiState {
        val unmarkedCount: Int get() = questions.count { it.questionId !in marks }
        val firstUnmarkedIndex: Int get() = questions.indexOfFirst { it.questionId !in marks }
    }
}
