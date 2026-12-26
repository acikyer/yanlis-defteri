package com.yanlisdefteri.app.ui.results

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.LocalDate

private const val KEY_CURRENT = "duplicate_current"
private const val KEY_DECIDED = "duplicate_decided"

data class DuplicateUiState(
    val pair: DuplicatePair? = null,
    val loadError: ResultsError? = null,
    val actionError: ResultsError? = null,
    val deciding: Boolean = false,
    val closed: Boolean = false,
    val today: LocalDate = LocalDate.now(),
)

class DuplicateViewModel(
    private val gateway: ResultsGateway,
    private val saved: SavedStateHandle,
    firstQuestionId: Long,
    private val today: () -> LocalDate = LocalDate::now,
) : ViewModel() {
    private val mutableState = MutableStateFlow(DuplicateUiState(today = today()))
    val state: StateFlow<DuplicateUiState> = mutableState.asStateFlow()

    private var currentId: Long = saved[KEY_CURRENT] ?: firstQuestionId
    private var watching: Job? = null

    init {
        watch()
    }

    fun retry() {
        mutableState.update { it.copy(loadError = null) }
        watch()
    }

    fun discardNew() = decide { gateway.discardDraft(it) }

    fun keepBoth() = decide { gateway.keepBoth(it) }

    private fun watch() {
        watching?.cancel()
        watching =
            viewModelScope.launch {
                gateway
                    .observeDuplicate(currentId)
                    .catch { error -> mutableState.update { it.copy(loadError = ResultsError.of(error)) } }
                    .collect(::show)
            }
    }

    private fun show(pair: DuplicatePair?) {
        // Karar sürerken gelen boşluk kendi işlemimizin sonucudur; ekranı kapatmaz.
        if (mutableState.value.deciding) return
        mutableState.update { it.copy(pair = pair, closed = pair == null, today = today()) }
    }

    private fun decide(action: suspend (Long) -> Unit) {
        val current = mutableState.value
        if (current.deciding || current.closed || current.pair == null) return
        mutableState.update { it.copy(deciding = true, actionError = null) }
        val id = currentId
        viewModelScope.launch {
            try {
                action(id)
                advance(id)
            } catch (error: CancellationException) {
                throw error
            } catch (
                @Suppress("TooGenericExceptionCaught") error: Exception,
            ) {
                mutableState.update { it.copy(deciding = false, actionError = ResultsError.of(error)) }
                watch()
            }
        }
    }

    private suspend fun advance(decidedId: Long) {
        watching?.cancel()
        val decided = (saved.get<LongArray>(KEY_DECIDED) ?: LongArray(0)) + decidedId
        saved[KEY_DECIDED] = decided
        val next = nextDuplicate(decided)
        if (next == null) {
            mutableState.update { it.copy(closed = true) }
        } else {
            currentId = next
            saved[KEY_CURRENT] = next
            mutableState.value = DuplicateUiState(today = today())
            watch()
        }
    }

    private suspend fun nextDuplicate(decided: LongArray): Long? =
        gateway
            .observe()
            // Karar kaydedildi; liste okunamazsa Sonuçlar'a dönülür, hata orada görünür.
            .catch { emit(ResultsSnapshot()) }
            .first()
            .drafts
            .firstOrNull { it.duplicateOf != null && it.id !in decided }
            ?.id

    companion object {
        fun factory(
            gateway: ResultsGateway,
            questionId: Long,
        ): ViewModelProvider.Factory =
            viewModelFactory { initializer { DuplicateViewModel(gateway, createSavedStateHandle(), questionId) } }
    }
}
