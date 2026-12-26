package com.yanlisdefteri.app.ui.queue

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.yanlisdefteri.app.capture.PhotoQueue
import com.yanlisdefteri.app.capture.QueueItem
import com.yanlisdefteri.app.capture.QueueStatus
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn
import java.time.Clock
import java.time.Instant
import java.time.ZoneId

private const val STOP_TIMEOUT_MS = 5_000L

data class OfflineQueueUiState(
    val loading: Boolean = true,
    val pending: List<QueueItem> = emptyList(),
    val online: Boolean = false,
    val now: Instant = Instant.EPOCH,
    val zone: ZoneId = ZoneId.of("UTC"),
) {
    val firstQuestionId: String? get() = pending.firstNotNullOfOrNull { it.questionId }
}

class OfflineQueueViewModel(
    queue: PhotoQueue,
    connectivity: Connectivity,
    clock: Clock,
) : ViewModel() {
    val state: StateFlow<OfflineQueueUiState> =
        combine(queue.items, connectivity.online.onStart { emit(false) }) { items, online ->
            OfflineQueueUiState(
                loading = false,
                pending = items.filter { it.status == QueueStatus.LABEL_PENDING },
                online = online,
                now = clock.instant(),
                zone = clock.zone,
            )
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), OfflineQueueUiState())
}
