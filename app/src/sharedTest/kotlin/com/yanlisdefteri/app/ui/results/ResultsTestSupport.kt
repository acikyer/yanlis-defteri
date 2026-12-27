package com.yanlisdefteri.app.ui.results

fun recordingActions(events: MutableList<String>) =
    ResultsActions(
        onBack = { events += "back" },
        onEdit = { events += "edit $it" },
        onDuplicate = { events += "duplicate $it" },
        onRetake = { events += "retake $it" },
        onKeepAnyway = { events += "keep $it" },
        onRetryPhoto = { events += "retryPhoto $it" },
        onDiscardPhoto = { events += "discardPhoto $it" },
        onSplit = { events += "split $it" },
        onSave = { ids, keep -> events += if (keep) "save $ids ikisi de" else "save $ids" },
        onRetry = { events += "retry" },
    )

fun loaded(
    drafts: List<DraftQuestion> = emptyList(),
    failed: List<FailedPhoto> = emptyList(),
    processing: Int = 0,
) = ResultsUiState(loading = false, snapshot = ResultsSnapshot(drafts, failed, processing), today = TODAY)
