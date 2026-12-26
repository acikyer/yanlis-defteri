package com.yanlisdefteri.app.ui.notebook

import androidx.compose.runtime.staticCompositionLocalOf
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.yanlisdefteri.app.ui.Loaded
import com.yanlisdefteri.app.ui.RetryableFlow
import com.yanlisdefteri.app.ui.reportFailure
import com.yanlisdefteri.app.ui.todayFlow
import com.yanlisdefteri.core.curriculum.Curriculum
import com.yanlisdefteri.core.notebook.EntryFilter
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.Clock
import java.time.LocalDate

/** Testler süzmeyi eşzamanlı çalıştırmak için değiştirir. */
val LocalFilterDispatcher = staticCompositionLocalOf<CoroutineDispatcher> { Dispatchers.Default }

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
        val filter: EntryFilter,
        /** Seçim sırasıyla. */
        val selection: List<String>,
        val today: LocalDate,
        val updatedCount: Int? = null,
        val curriculum: Curriculum = Curriculum(1, emptyList()),
    ) : NotebookUiState
}

@OptIn(ExperimentalCoroutinesApi::class)
class NotebookViewModel(
    private val handle: SavedStateHandle,
    private val source: NotebookSource,
    private val clock: Clock,
    computeDispatcher: CoroutineDispatcher = Dispatchers.Default,
) : ViewModel() {
    private val content = RetryableFlow(source.questions.combine(source.curriculum, ::Pair))
    private val updatedCount = MutableStateFlow<Int?>(null)
    private val mutableBulk = MutableStateFlow(BulkStatus.IDLE)
    val bulk: StateFlow<BulkStatus> = mutableBulk.asStateFlow()

    // Rota parametreleri yalnız kaydedilmiş süzgeç yokken başlangıç değeridir.
    private val initialFilter =
        EntryFilter(
            topicIds = setOfNotNull(handle.get<String>("topicId")),
            book = handle.get<String>("bookName"),
            test = handle.get<String>("testName"),
        ).encode()

    val state: StateFlow<NotebookUiState> =
        combine(
            content.flow,
            handle.getStateFlow(FILTER_KEY, initialFilter),
            handle.getStateFlow(SELECTION_KEY, ArrayList<String>()),
            todayFlow(clock),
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
                    val (questions, curriculum) = loaded.value
                    ready(questions, decodeFilter(encoded), selected, day).copy(updatedCount = updated, curriculum = curriculum)
                }
            }
        }.flowOn(computeDispatcher)
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT), NotebookUiState.Loading)

    val filter: EntryFilter get() = decodeFilter(handle[FILTER_KEY] ?: initialFilter)

    fun setFilter(filter: EntryFilter) {
        handle[FILTER_KEY] = filter.encode()
    }

    private val selection: List<String> get() = handle.get<ArrayList<String>>(SELECTION_KEY).orEmpty()

    private fun select(ids: List<String>) {
        handle[SELECTION_KEY] = ArrayList(ids)
    }

    fun toggleSelection(id: String) = select(if (id in selection) selection - id else selection + id)

    fun selectAll() {
        val ready = state.value as? NotebookUiState.Ready ?: return
        // Ekran durumu arka planda hesaplandığı için süzgeç ve seçim kayıttan okunur.
        val visible = filter.matching(ready.all, ready.today)
        select((selection + visible.map { it.id }).distinct())
    }

    fun clearSelection() = select(emptyList())

    fun applyTags(patch: TagPatch) {
        val ready = state.value as? NotebookUiState.Ready ?: return
        val ids = selection.intersect(ready.all.mapTo(HashSet()) { it.id })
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

    fun retry() = content.retry()

    @Suppress("TooGenericExceptionCaught")
    private suspend fun write(
        ids: Set<String>,
        patch: TagPatch,
    ): BulkStatus =
        try {
            source.applyTags(ids, patch)
            // Yazma sürerken eklenen seçim korunur.
            select(selection - ids)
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
    filter: EntryFilter,
    selected: List<String>,
    day: LocalDate,
): NotebookUiState.Ready {
    val existing = all.mapTo(HashSet()) { it.id }
    return NotebookUiState.Ready(
        all = all,
        visible = filter.matching(all, day),
        filter = filter,
        selection = selected.filter { it in existing },
        today = day,
    )
}
