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
import kotlinx.coroutines.delay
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
private const val DECISION_LOCK_MILLIS = 500L

data class DuplicateUiState(
    val questionId: String = "",
    val pair: DuplicatePair? = null,
    /** Yenisi de defterdeyse onu çıkarmak silmektir. */
    val savedQuestion: Boolean = false,
    val loadError: ResultsError? = null,
    val actionError: ResultsError? = null,
    val deciding: Boolean = false,
    val locked: Boolean = false,
    val closed: Boolean = false,
    /** Defterdeki soru silindi; altındaki Soru bilgisi de kapanmalı. */
    val removed: Boolean = false,
    val today: LocalDate = LocalDate.now(),
)

class DuplicateViewModel(
    private val gateway: ResultsGateway,
    private val saved: SavedStateHandle,
    firstQuestionId: String,
    /** Soru bilgisinden açıldıysa karar yalnız bu soru içindir; sıradaki taslağa geçilmez. */
    private val savedQuestion: Boolean = false,
    private val today: () -> LocalDate = LocalDate::now,
) : ViewModel() {
    private var currentId: String = saved[KEY_CURRENT] ?: firstQuestionId
    private var watching: Job? = null
    private var unlocking: Job? = null

    private val mutableState =
        MutableStateFlow(DuplicateUiState(questionId = currentId, savedQuestion = savedQuestion, today = today()))
    val state: StateFlow<DuplicateUiState> = mutableState.asStateFlow()

    init {
        watch()
    }

    fun retry() {
        mutableState.update { it.copy(loadError = null) }
        watch()
    }

    fun discardNew(questionId: String) =
        decide(questionId, removes = savedQuestion) {
            if (savedQuestion) gateway.discardSavedDuplicate(it) else gateway.discardDraft(it)
        }

    fun keepBoth(questionId: String) = decide(questionId) { gateway.keepBoth(it) }

    private fun watch() {
        watching?.cancel()
        watching =
            viewModelScope.launch {
                val pairs =
                    if (savedQuestion) {
                        gateway.observeSavedDuplicate(currentId)
                    } else {
                        gateway.observeDuplicate(currentId)
                    }
                pairs
                    .catch { error -> mutableState.update { it.copy(loadError = ResultsError.of(error)) } }
                    .collect(::show)
            }
    }

    private fun show(pair: DuplicatePair?) {
        // Karar sürerken gelen boşluk kendi işlemimizin sonucudur; ekranı kapatmaz.
        if (mutableState.value.deciding) return
        if (pair == null) {
            skip()
            return
        }
        mutableState.update { it.copy(pair = pair, today = today()) }
        if (mutableState.value.locked) unlockLater()
    }

    private fun skip() {
        mutableState.update { it.copy(deciding = true) }
        val id = currentId
        viewModelScope.launch { advance(id) }
    }

    // Yeni çift, eskisine yönelik ikinci dokunuşla karara bağlanmasın.
    private fun unlockLater() {
        if (unlocking?.isActive == true) return
        unlocking =
            viewModelScope.launch {
                delay(DECISION_LOCK_MILLIS)
                mutableState.update { it.copy(locked = false) }
            }
    }

    private fun decide(
        questionId: String,
        removes: Boolean = false,
        action: suspend (String) -> Unit,
    ) {
        val current = mutableState.value
        val busy = current.deciding || current.locked || current.closed
        if (questionId != currentId || busy || current.pair == null) return
        mutableState.update { it.copy(deciding = true, actionError = null) }
        val id = currentId
        viewModelScope.launch {
            try {
                action(id)
                advance(id, removes)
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

    private suspend fun advance(
        decidedId: String,
        removed: Boolean = false,
    ) {
        watching?.cancel()
        if (savedQuestion) {
            mutableState.update { it.copy(closed = true, removed = removed) }
            return
        }
        val decided = (saved.get<Array<String>>(KEY_DECIDED)?.toList().orEmpty() + decidedId).toTypedArray()
        saved[KEY_DECIDED] = decided
        val next = nextDuplicate(decided)
        if (next == null) {
            mutableState.update { it.copy(closed = true) }
        } else {
            currentId = next
            saved[KEY_CURRENT] = next
            unlocking?.cancel()
            mutableState.value = DuplicateUiState(questionId = next, locked = true, today = today())
            watch()
        }
    }

    private suspend fun nextDuplicate(decided: Array<String>): String? =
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
            questionId: String,
            savedQuestion: Boolean = false,
        ): ViewModelProvider.Factory =
            viewModelFactory {
                initializer { DuplicateViewModel(gateway, createSavedStateHandle(), questionId, savedQuestion) }
            }
    }
}
