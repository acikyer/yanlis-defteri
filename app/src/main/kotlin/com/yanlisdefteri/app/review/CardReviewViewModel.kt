package com.yanlisdefteri.app.review

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate

class CardReviewViewModel(
    saved: SavedStateHandle,
    private val gateway: ReviewGateway,
    private val settings: ReviewSettingsGateway,
    private val today: () -> LocalDate,
) : ViewModel() {
    private val session = ReviewSession(saved)
    private val mutableState = MutableStateFlow<ReviewUiState>(ReviewUiState.Loading)
    val state: StateFlow<ReviewUiState> = mutableState.asStateFlow()
    private var loadJob: Job? = null

    init {
        load()
    }

    fun retry() {
        if (mutableState.value == ReviewUiState.LoadError) load()
    }

    fun continueSession() {
        if (mutableState.value !is ReviewUiState.Done) return
        session.clear()
        load()
    }

    fun turn(showBack: Boolean) {
        val current = mutableState.value as? ReviewUiState.Card ?: return
        if (showBack && current.card.solutionImage == null) return
        session.showBack = showBack
        mutableState.value = current.copy(showBack = showBack)
    }

    fun mark(
        questionId: Long,
        solved: Boolean,
    ) {
        val current = mutableState.value as? ReviewUiState.Card ?: return
        if (current.saving || current.card.questionId != questionId) return
        mutableState.value = current.copy(saving = true, saveFailed = false)
        viewModelScope.launch {
            val written =
                attempt("Tekrar sonucunu kaydetme") {
                    // Hemen ardından Kapat'a basılsa da işaret yarıda kalmasın.
                    withContext(NonCancellable) { gateway.recordResult(questionId, solved, today()) }
                }
            if (written == null) {
                mutableState.value = current.copy(saveFailed = true, showBack = session.showBack)
            } else {
                session.advance(solved)
                mutableState.value = attempt("Sıradaki kartı gösterme") { present() } ?: ReviewUiState.LoadError
            }
        }
    }

    private fun load() {
        if (loadJob?.isActive == true) return
        mutableState.value = ReviewUiState.Loading
        loadJob =
            viewModelScope.launch {
                mutableState.value = attempt("Tekrar oturumunu açma") { open() } ?: ReviewUiState.LoadError
            }
    }

    private suspend fun open(): ReviewUiState {
        val ids = session.storedIds ?: return startNew()
        session.restore(gateway.cards(ids))
        // Saklanan soruların hepsi silinmişse gösterilecek özet de yoktur.
        return if (session.cards.isEmpty() && session.solved + session.failed == 0) startNew() else present()
    }

    private suspend fun startNew(): ReviewUiState {
        val date = today()
        val goal = settings.settings.first().dailyGoal
        val remaining = goal - gateway.progress(date).first().doneToday
        val cards = gateway.dueCards(date).take(if (remaining > 0) remaining else goal)
        if (cards.isEmpty()) {
            session.clear()
            return ReviewUiState.Empty
        }
        session.start(cards, date)
        return present()
    }

    private suspend fun present(): ReviewUiState {
        val card = session.cards.getOrNull(session.index) ?: return summary()
        return ReviewUiState.Card(
            card = card,
            position = session.index + 1,
            total = session.cards.size,
            today = today(),
            showBack = session.showBack && card.solutionImage != null,
        )
    }

    private suspend fun summary(): ReviewUiState {
        val progress = gateway.progress(today()).first()
        val goal = settings.settings.first().dailyGoal
        return ReviewUiState.Done(
            goalReached = progress.doneToday >= goal,
            solved = session.solved,
            failed = session.failed,
            hasMore = progress.dueCount > 0,
        )
    }
}
