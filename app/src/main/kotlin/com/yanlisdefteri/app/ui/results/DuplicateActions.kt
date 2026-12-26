package com.yanlisdefteri.app.ui.results

data class DuplicateActions(
    val onBack: () -> Unit,
    val onDiscardNew: (questionId: String) -> Unit,
    val onKeepBoth: (questionId: String) -> Unit,
    val onRetry: () -> Unit,
)
