package com.yanlisdefteri.app.ui.queue

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.yanlisdefteri.app.capture.PhotoQueue
import com.yanlisdefteri.app.capture.QueueItem
import com.yanlisdefteri.app.processing.LabelProblem
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn
import java.time.Clock
import java.time.Instant
import java.time.ZoneId

private const val STOP_TIMEOUT_MS = 5_000L
private const val REPLAY_EXPIRATION_MS = 0L

data class OfflineQueueUiState(
    val loading: Boolean = true,
    val pending: List<QueueItem> = emptyList(),
    val online: Boolean = false,
    val labelProblem: LabelProblem? = null,
    val now: Instant = Instant.EPOCH,
    val zone: ZoneId = ZoneId.of("UTC"),
) {
    // Elle etiketlenen soru beklemeye devam eder; sıradakine geçilebilsin.
    val labelQuestionId: String?
        get() {
            val labellable = pending.filter { it.questionId != null }
            return (labellable.firstOrNull { !it.lessonChosen } ?: labellable.firstOrNull())?.questionId
        }
}

class OfflineQueueViewModel(
    queue: PhotoQueue,
    connectivity: Connectivity,
    clock: Clock,
) : ViewModel() {
    val state: StateFlow<OfflineQueueUiState> =
        combine(
            queue.labelPending,
            connectivity.online.onStart { emit(false) },
            queue.labelProblem,
        ) { items, online, problem ->
            OfflineQueueUiState(
                loading = false,
                pending = items,
                online = online,
                labelProblem = problem,
                now = clock.instant(),
                zone = clock.zone,
            )
        }.stateIn(
            viewModelScope,
            // Paylaşım durunca eski liste silinir; yenisi gelmeden etiketlenmiş soru açılmasın.
            SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS, REPLAY_EXPIRATION_MS),
            OfflineQueueUiState(),
        )
}
