package com.yanlisdefteri.app.ui.results

data class DuplicateActions(
    val onBack: () -> Unit,
    val onDiscardNew: (questionId: Long) -> Unit,
    val onKeepBoth: (questionId: Long) -> Unit,
    val onRetry: () -> Unit,
)
