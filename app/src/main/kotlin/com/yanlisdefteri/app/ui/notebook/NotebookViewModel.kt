package com.yanlisdefteri.app.ui.notebook

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.yanlisdefteri.app.ui.Loaded
import com.yanlisdefteri.app.ui.RetryableFlow
import com.yanlisdefteri.app.ui.reportFailure
import com.yanlisdefteri.core.model.Subject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.Clock
import java.time.LocalDate

private const val FILTER_KEY = "filter"
private const val SELECTION_KEY = "selection"
internal const val STOP_TIMEOUT = 5_000L

enum class BulkStatus { IDLE, SAVING, FAILED, DONE }

sealed interface NotebookUiState {
    data object Loading : NotebookUiState

    data object Failed : NotebookUiState

    data class Ready(
        val all: List<NotebookQuestion>,
        val visible: List<NotebookQuestion>,
        val filter: NotebookFilter,
        /** Seçim sırasıyla. */
        val selection: List<Long>,
        val today: LocalDate,
        val updatedCount: Int? = null,
        val topics: Map<Subject, List<NotebookTopic>> = emptyMap(),
    ) : NotebookUiState
}

@OptIn(ExperimentalCoroutinesApi::class)
class NotebookViewModel(
    private val handle: SavedStateHandle,
    private val source: NotebookSource,
    private val clock: Clock,
) : ViewModel() {
    private val topics = source.topics
    private val questions = RetryableFlow(source.questions)
    private val today = MutableStateFlow(LocalDate.now(clock))
    private val updatedCount = MutableStateFlow<Int?>(null)
    private val mutableBulk = MutableStateFlow(BulkStatus.IDLE)
    val bulk: StateFlow<BulkStatus> = mutableBulk.asStateFlow()

    // Rota parametreleri yalnız kaydedilmiş süzgeç yokken başlangıç değeridir.
    private val initialFilter =
        NotebookFilter(
            topicIds = setOfNotNull(handle.get<String>("topicId")),
            bookName = handle.get<String>("bookName"),
            testName = handle.get<String>("testName"),
        ).encode()

    val state: StateFlow<NotebookUiState> =
        combine(
            questions.flow,
            handle.getStateFlow(FILTER_KEY, initialFilter),
            handle.getStateFlow(SELECTION_KEY, LongArray(0)),
            today,
            updatedCount,
        ) { loaded, encoded, selected, day, updated ->
            when (loaded) {
                Loaded.Pending -> {
                    NotebookUiState.Loading
                }

                Loaded.Failed -> {
                    NotebookUiState.Failed
                }

                is Loaded.Value -> {
                    ready(loaded.value, decodeFilter(encoded), selected, day).copy(updatedCount = updated, topics = topics)
                }
            }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT), NotebookUiState.Loading)

    val filter: NotebookFilter get() = decodeFilter(handle[FILTER_KEY] ?: initialFilter)

    fun setFilter(filter: NotebookFilter) {
        handle[FILTER_KEY] = filter.encode()
    }

    fun toggleSelection(id: Long) {
        val current = handle.get<LongArray>(SELECTION_KEY)?.toList().orEmpty()
        handle[SELECTION_KEY] = (if (id in current) current - id else current + id).toLongArray()
    }

    fun selectAll() {
        val ready = state.value as? NotebookUiState.Ready ?: return
        handle[SELECTION_KEY] = (ready.selection + ready.visible.map { it.id }).distinct().toLongArray()
    }

    fun clearSelection() {
        handle[SELECTION_KEY] = LongArray(0)
    }

    fun applyTags(patch: TagPatch) {
        val ids = (state.value as? NotebookUiState.Ready)?.selection.orEmpty().toSet()
        if (ids.isEmpty() || patch.isEmpty || mutableBulk.value == BulkStatus.SAVING) return
        mutableBulk.value = BulkStatus.SAVING
        viewModelScope.launch {
            mutableBulk.value = write(ids, patch)
        }
    }

    fun resetBulk() {
        mutableBulk.update { if (it == BulkStatus.SAVING) it else BulkStatus.IDLE }
    }

    fun dismissNotice() {
        updatedCount.value = null
    }

    fun retry() = questions.retry()

    fun refreshToday() {
        today.value = LocalDate.now(clock)
    }

    @Suppress("TooGenericExceptionCaught")
    private suspend fun write(
        ids: Set<Long>,
        patch: TagPatch,
    ): BulkStatus =
        try {
            source.applyTags(ids, patch)
            // Yazma sürerken eklenen seçim korunur.
            val current = handle.get<LongArray>(SELECTION_KEY)?.toList().orEmpty()
            handle[SELECTION_KEY] = (current - ids).toLongArray()
            updatedCount.value = ids.size
            BulkStatus.DONE
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            reportFailure(e)
            BulkStatus.FAILED
        }
}

private fun ready(
    all: List<NotebookQuestion>,
    filter: NotebookFilter,
    selected: LongArray,
    day: LocalDate,
): NotebookUiState.Ready {
    val existing = all.mapTo(HashSet()) { it.id }
    return NotebookUiState.Ready(
        all = all,
        visible = filter.apply(all, day),
        filter = filter,
        selection = selected.filter { it in existing },
        today = day,
    )
}
