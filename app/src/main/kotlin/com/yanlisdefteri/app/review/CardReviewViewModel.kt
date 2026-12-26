package com.yanlisdefteri.app.review

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.yanlisdefteri.core.review.DailyGoal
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
    private var shownOn: LocalDate? = null

    init {
        load()
    }

    fun retry() {
        if (mutableState.value == ReviewUiState.LoadError) load()
    }

    /** Ekran açıkken gün değiştiyse eski özet ve "dün" yazıları kalmasın. */
    fun onResume() {
        val date = today()
        if (shownOn == null || shownOn == date) return
        when (val current = mutableState.value) {
            is ReviewUiState.Card -> show(current.copy(today = date))
            is ReviewUiState.Done -> continueSession()
            ReviewUiState.Empty -> load()
            ReviewUiState.Loading, ReviewUiState.LoadError -> Unit
        }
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
        questionId: String,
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
                val latest = mutableState.value as? ReviewUiState.Card ?: current
                mutableState.value = latest.copy(saving = false, saveFailed = true)
            } else {
                if (written) session.advance(solved, today()) else session.skip()
                show(attempt("Sıradaki kartı gösterme") { present() } ?: ReviewUiState.LoadError)
            }
        }
    }

    private fun load() {
        if (loadJob?.isActive == true) return
        mutableState.value = ReviewUiState.Loading
        loadJob =
            viewModelScope.launch {
                show(attempt("Tekrar oturumunu açma") { open() } ?: ReviewUiState.LoadError)
            }
    }

    private fun show(next: ReviewUiState) {
        shownOn = today()
        mutableState.value = next
    }

    private suspend fun open(): ReviewUiState {
        val ids = session.storedIds ?: return startNew()
        session.restore(gateway.cards(ids))
        return if (session.isOver(today())) startNew() else present()
    }

    private suspend fun startNew(): ReviewUiState {
        val date = today()
        val goal = settings.settings.first().dailyGoal
        val done = gateway.progress(date).first().doneToday
        val due = gateway.dueCards(date)
        val remaining = DailyGoal.remainingToday(due.size, goal, done)
        val cards = due.take(if (remaining > 0) remaining else goal)
        if (cards.isEmpty()) {
            session.clear()
            return ReviewUiState.Empty
        }
        session.start(cards, date)
        return present()
    }

    private suspend fun present(): ReviewUiState {
        val card = session.cards.getOrNull(session.index) ?: return summarize(session, gateway, settings, today())
        return ReviewUiState.Card(
            card = card,
            position = session.index + 1,
            total = session.cards.size,
            today = today(),
            showBack = session.showBack && card.solutionImage != null,
        )
    }
}

private suspend fun summarize(
    session: ReviewSession,
    gateway: ReviewGateway,
    settings: ReviewSettingsGateway,
    date: LocalDate,
): ReviewUiState {
    val progress = gateway.progress(date).first()
    val goal = settings.settings.first().dailyGoal
    return ReviewUiState.Done(
        goalReached = progress.doneToday >= goal,
        solved = session.solved,
        failed = session.failed,
        hasMore = progress.dueCount > 0,
    )
}
