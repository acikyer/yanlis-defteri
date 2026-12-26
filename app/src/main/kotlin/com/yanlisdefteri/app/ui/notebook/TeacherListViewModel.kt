package com.yanlisdefteri.app.ui.notebook

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.yanlisdefteri.app.ui.Loaded
import com.yanlisdefteri.app.ui.RetryableFlow
import com.yanlisdefteri.app.ui.reportFailure
import com.yanlisdefteri.app.ui.todayFlow
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.Clock
import java.time.LocalDate

private const val UNDO_KEY = "undoId"

sealed interface TeacherUiState {
    data object Loading : TeacherUiState

    data object Failed : TeacherUiState

    data class Ready(
        val questions: List<NotebookQuestion>,
        val today: LocalDate,
        val undoId: String? = null,
        val writeFailed: Boolean = false,
    ) : TeacherUiState
}

class TeacherListViewModel(
    private val handle: SavedStateHandle,
    private val source: NotebookSource,
    clock: Clock,
) : ViewModel() {
    private val questions = RetryableFlow(source.questions)
    private val writeFailed = MutableStateFlow(false)

    val state: StateFlow<TeacherUiState> =
        combine(
            questions.flow,
            handle.getStateFlow<String?>(UNDO_KEY, null),
            writeFailed,
            todayFlow(clock),
        ) { loaded, undoId, failed, today ->
            when (loaded) {
                Loaded.Pending -> {
                    TeacherUiState.Loading
                }

                Loaded.Failed -> {
                    TeacherUiState.Failed
                }

                is Loaded.Value -> {
                    val waiting = loaded.value.filter { it.askTeacher }
                    TeacherUiState.Ready(waiting, today, undoId, failed)
                }
            }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT), TeacherUiState.Loading)

    fun markAsked(id: String) = write(id, ask = false) { handle[UNDO_KEY] = id }

    fun undo() {
        val id = handle.get<String?>(UNDO_KEY) ?: return
        write(id, ask = true) { handle[UNDO_KEY] = null }
    }

    fun dismissUndo() {
        handle[UNDO_KEY] = null
    }

    fun dismissError() {
        writeFailed.value = false
    }

    fun retry() = questions.retry()

    @Suppress("TooGenericExceptionCaught")
    private fun write(
        id: String,
        ask: Boolean,
        onSuccess: () -> Unit,
    ) {
        viewModelScope.launch {
            try {
                source.setAskTeacher(id, ask)
                writeFailed.value = false
                onSuccess()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                reportFailure(e)
                writeFailed.value = true
            }
        }
    }
}
