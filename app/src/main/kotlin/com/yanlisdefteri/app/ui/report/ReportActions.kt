package com.yanlisdefteri.app.ui.report

data class ReportActions(
    val onBack: () -> Unit,
    val onShare: () -> Unit,
    val onMakePdf: () -> Unit,
    val onTopicClick: (String) -> Unit,
    val onRetry: () -> Unit,
)
