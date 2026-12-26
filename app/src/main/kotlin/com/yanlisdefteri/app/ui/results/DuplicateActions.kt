package com.yanlisdefteri.app.ui.results

data class DuplicateActions(
    val onBack: () -> Unit,
    val onDiscardNew: () -> Unit,
    val onKeepBoth: () -> Unit,
    val onRetry: () -> Unit,
)
