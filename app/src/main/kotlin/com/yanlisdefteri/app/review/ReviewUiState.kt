package com.yanlisdefteri.app.review

import java.time.LocalDate

sealed interface ReviewUiState {
    data object Loading : ReviewUiState

    data object LoadError : ReviewUiState

    data object Empty : ReviewUiState

    data class Card(
        val card: ReviewCard,
        val position: Int,
        val total: Int,
        val today: LocalDate,
        val showBack: Boolean = false,
        val saving: Boolean = false,
        val saveFailed: Boolean = false,
    ) : ReviewUiState

    data class Done(
        val goalReached: Boolean,
        val solved: Int,
        val failed: Int,
        val hasMore: Boolean,
    ) : ReviewUiState
}

data class ReviewActions(
    val onClose: () -> Unit,
    val onMark: (questionId: String, solved: Boolean) -> Unit,
    val onTurn: (showBack: Boolean) -> Unit,
    val onRetry: () -> Unit,
    val onContinue: () -> Unit,
    /** "Ana ekrana dön"; Kapat ise altta kalan ekrana döner. */
    val onHome: () -> Unit = onClose,
)
