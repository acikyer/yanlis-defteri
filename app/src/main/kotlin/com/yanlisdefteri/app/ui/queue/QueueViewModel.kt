package com.yanlisdefteri.app.ui.queue

import android.database.SQLException
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.yanlisdefteri.app.capture.CaptureOutbox
import com.yanlisdefteri.app.capture.PhotoQueue
import com.yanlisdefteri.app.capture.QueueItem
import com.yanlisdefteri.app.capture.QueueStatus
import com.yanlisdefteri.app.processing.LabelProblem
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.IOException

private const val STOP_TIMEOUT_MS = 5_000L

data class QueueUiState(
    val loading: Boolean = true,
    val items: List<QueueItem> = emptyList(),
    val online: Boolean = true,
    val notificationsEnabled: Boolean = true,
    val askNotification: Boolean = false,
    val retrying: Set<String> = emptySet(),
    val retryFailed: Boolean = false,
    /** Çekilmiş ama sıraya yazılamamış fotoğraflar. */
    val unsavedCount: Int = 0,
    /** Önceki partilerden kalanlar dahil etiket bekleyen soru sayısı. */
    val labelPendingCount: Int = 0,
    val labelProblem: LabelProblem? = null,
) {
    private val batch: List<QueueItem> get() = items.filterNot { it.earlier }
    val batchSize: Int get() = batch.size
    val readyCount: Int get() = batch.count { it.status == QueueStatus.READY || it.status == QueueStatus.LABEL_PENDING }
    val retakeCount: Int get() = batch.count { it.status == QueueStatus.RETAKE }
    val failedCount: Int get() = batch.count { it.status == QueueStatus.FAILED }
    val doneCount: Int get() = readyCount + retakeCount + failedCount
    val allDone: Boolean get() = batchSize > 0 && doneCount == batchSize
}

private data class Local(
    val notificationsEnabled: Boolean,
    val canAsk: Boolean,
    val retrying: Set<String> = emptySet(),
    val retryFailed: Boolean = false,
)

class UnsavedActions(
    val retry: () -> Unit = {},
    val delete: () -> Unit = {},
)

class QueueViewModel(
    private val queue: PhotoQueue,
    connectivity: Connectivity,
    private val notifications: NotificationPermission,
    private val outbox: CaptureOutbox,
) : ViewModel() {
    private val local = MutableStateFlow(Local(notifications.isEnabled(), notifications.shouldRequest()))

    val state: StateFlow<QueueUiState> =
        combine(
            queue.items,
            combine(queue.labelPending, queue.labelProblem, ::Pair),
            connectivity.online.onStart { emit(true) },
            local,
            outbox.state,
        ) { items, (pending, problem), online, current, unsaved ->
            toState(items, online, current)
                .copy(unsavedCount = unsaved.failed.size, labelPendingCount = pending.size, labelProblem = problem)
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), QueueUiState())

    fun onRetry(photoId: String) {
        if (photoId in local.value.retrying) return
        local.update { it.copy(retrying = it.retrying + photoId, retryFailed = false) }
        viewModelScope.launch {
            try {
                queue.retry(photoId)
            } catch (_: IOException) {
                local.update { it.copy(retryFailed = true) }
            } catch (_: SQLException) {
                local.update { it.copy(retryFailed = true) }
            } finally {
                local.update { it.copy(retrying = it.retrying - photoId) }
            }
        }
    }

    fun onScreenResumed() {
        refreshNotifications()
        outbox.resume()
    }

    fun onRetryUnsaved() {
        outbox.retry()
    }

    fun onDeleteUnsaved() {
        outbox.discard(
            outbox.state.value.failed
                .map { it.id },
        )
    }

    fun onNotificationRequested() {
        notifications.markRequested()
        local.update { it.copy(canAsk = false) }
    }

    fun refreshNotifications() {
        local.update { it.copy(notificationsEnabled = notifications.isEnabled()) }
    }

    private fun toState(
        items: List<QueueItem>,
        online: Boolean,
        current: Local,
    ): QueueUiState {
        val working = items.any { it.status == QueueStatus.QUEUED || it.status == QueueStatus.PROCESSING }
        return QueueUiState(
            loading = false,
            items = items,
            online = online,
            notificationsEnabled = current.notificationsEnabled,
            askNotification = current.canAsk && working,
            retrying = current.retrying,
            retryFailed = current.retryFailed,
        )
    }
}
