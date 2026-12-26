package com.yanlisdefteri.app.exam

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.io.IOException
import java.time.Clock
import java.time.LocalDate

private const val TICK_MILLIS = 250L
private const val TAG = "Exam"

// Her işlev aynı durumu yazan tek bir olay; bölmek durumu iki sınıfa dağıtırdı.
@Suppress("TooManyFunctions", "TooGenericExceptionCaught")
class ExamViewModel(
    private val gateway: ExamGateway,
    private val store: ExamStore,
    private val clock: Clock,
) : ViewModel() {
    private val mutableState = MutableStateFlow<ExamUiState>(ExamUiState.Loading)
    val state: StateFlow<ExamUiState> = mutableState.asStateFlow()

    private var session: ExamSession? = null
    private var questions: List<ExamQuestion> = emptyList()
    private var ticker: Job? = null
    private var saving = false
    private var quitting = false
    private var blockedAttempts = 0
    private var error: ExamError? = null

    init {
        load()
    }

    fun load() {
        mutableState.value = ExamUiState.Loading
        viewModelScope.launch {
            try {
                restore()
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (failure: Exception) {
                Log.w(TAG, "Deneme açılamadı", failure)
                mutableState.value = ExamUiState.LoadFailed
            }
        }
    }

    fun select(index: Int) {
        val current = activeSession(ExamPhase.SOLVING) ?: return
        if (index !in current.questionIds.indices || index == current.position) return
        update(current.copy(position = index))
    }

    fun finish() {
        val current = activeSession(ExamPhase.SOLVING) ?: return
        update(current.copy(phase = ExamPhase.MARKING, timeUp = current.remainingSeconds(clock) == 0L))
    }

    fun mark(
        questionId: Long,
        solved: Boolean,
    ) {
        val current = activeSession(ExamPhase.MARKING) ?: return
        if (saving || current.recorded) return
        update(current.copy(marks = current.marks + (questionId to solved)))
    }

    fun save() {
        val current = activeSession(ExamPhase.MARKING)?.takeUnless { saving } ?: return
        if (current.questionIds.any { it !in current.marks }) {
            blockedAttempts++
            publish()
            return
        }
        saving = true
        error = null
        publish()
        viewModelScope.launch { record(current) }
    }

    fun quit() {
        if (saving || quitting) return
        quitting = true
        viewModelScope.launch {
            try {
                store.clear()
                ticker?.cancel()
                session = null
                mutableState.value = ExamUiState.Closed
            } catch (failure: IOException) {
                quitting = false
                fail(ExamError.STORE, failure)
                // Silme sürerken gelen tik sayacı durdurmuş olabilir.
                if (session?.phase == ExamPhase.SOLVING) startTicker()
            }
        }
    }

    private suspend fun restore() {
        val stored = store.load()
        if (stored == null) {
            mutableState.value = ExamUiState.Closed
            return
        }
        val found = gateway.questions(stored.questionIds).associateBy { it.questionId }
        val kept = stored.keepOnly(found.keys)
        if (kept.questionIds.isEmpty()) {
            store.clear()
            mutableState.value = ExamUiState.AllDeleted
            return
        }
        questions = kept.questionIds.map { found.getValue(it) }
        session = kept
        if (kept != stored) persist(kept)
        if (kept.phase == ExamPhase.SOLVING) startTicker() else publish()
    }

    private fun startTicker() {
        ticker?.cancel()
        ticker =
            viewModelScope.launch {
                var current = activeSession(ExamPhase.SOLVING)
                while (current != null && current.remainingSeconds(clock) > 0) {
                    publish()
                    delay(TICK_MILLIS)
                    current = activeSession(ExamPhase.SOLVING)
                }
                current?.let { update(it.copy(phase = ExamPhase.MARKING, timeUp = true)) }
            }
    }

    private suspend fun record(current: ExamSession) {
        try {
            if (!current.recorded) recordResults(current)
            store.clear()
            session = null
            mutableState.value = ExamUiState.Saved
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (failure: Exception) {
            saving = false
            fail(ExamError.SAVE, failure)
        }
    }

    private suspend fun recordResults(current: ExamSession) {
        gateway.recordResults(current.examId, current.marks, LocalDate.now(clock))
        val recorded = current.copy(recorded = true)
        session = recorded
        persist(recorded)
    }

    private fun activeSession(phase: ExamPhase): ExamSession? = session?.takeIf { it.phase == phase && !quitting }

    private fun update(next: ExamSession) {
        session = next
        publish()
        viewModelScope.launch { persist(next) }
    }

    private suspend fun persist(next: ExamSession) {
        try {
            store.save(next)
            if (error == ExamError.STORE) {
                error = null
                publish()
            }
        } catch (failure: IOException) {
            fail(ExamError.STORE, failure)
        }
    }

    private fun fail(
        kind: ExamError,
        failure: Exception,
    ) {
        Log.w(TAG, "Deneme hatası: $kind", failure)
        error = kind
        publish()
    }

    private fun publish() {
        val current = session ?: return
        mutableState.value =
            when (current.phase) {
                ExamPhase.SOLVING -> {
                    ExamUiState.Solving(
                        subject = current.subject,
                        questions = questions,
                        position = current.position,
                        remainingSeconds = current.remainingSeconds(clock),
                        totalMinutes = current.durationMinutes,
                        error = error,
                    )
                }

                ExamPhase.MARKING -> {
                    ExamUiState.Marking(
                        questions = questions,
                        marks = current.marks,
                        timeUp = current.timeUp,
                        saving = saving,
                        recorded = current.recorded,
                        error = error,
                        blockedAttempts = blockedAttempts,
                    )
                }
            }
    }
}
