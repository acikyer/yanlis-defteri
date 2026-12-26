package com.yanlisdefteri.app.exam

import android.util.Log
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.yanlisdefteri.core.model.Subject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.Clock
import java.util.UUID
import kotlin.random.Random

private const val KEY_SUBJECT = "subject"
private const val KEY_COUNT = "count"
private const val KEY_MINUTES = "minutes"

enum class SetupError { LOAD, START, NO_QUESTIONS }

data class ExamSetupState(
    val loading: Boolean = true,
    val subject: Subject = Subject.MATH,
    val available: Int = 0,
    val count: Int = 0,
    val minutes: Int = 0,
    val starting: Boolean = false,
    val error: SetupError? = null,
    val openExam: Boolean = false,
) {
    val canStart: Boolean get() = !loading && !starting && !openExam && error != SetupError.LOAD && count > 0
}

// Gateway'in hata türü bilinmiyor; her hata ekranda gösterilir.
@Suppress("TooManyFunctions", "TooGenericExceptionCaught")
class ExamSetupViewModel(
    private val saved: SavedStateHandle,
    private val gateway: ExamGateway,
    private val store: ExamStore,
    private val clock: Clock,
    private val random: Random,
) : ViewModel() {
    private val mutableState = MutableStateFlow(ExamSetupState())
    val state: StateFlow<ExamSetupState> = mutableState.asStateFlow()

    private var counts: Map<Subject, Int>? = null
    private var countsJob: Job? = null
    private var countsFailed = false
    private var sessionFailed = false

    init {
        observeCounts()
    }

    /** Ekrana her girişte: yarım deneme varsa doğrudan ona gidilir. */
    fun enter() {
        viewModelScope.launch {
            try {
                val pending = store.load() != null
                sessionFailed = false
                clearLoadError()
                if (pending) mutableState.update { it.copy(openExam = true) }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                sessionFailed = true
                report(SetupError.LOAD, error)
            }
        }
    }

    fun examOpened() {
        mutableState.update { it.copy(openExam = false, starting = false) }
    }

    fun retry() {
        // Okuma hatası ancak başarılı okumayla kalkar; o zamana dek başlatılamaz.
        mutableState.update { it.copy(loading = counts == null, error = it.loadError()) }
        observeCounts()
        enter()
    }

    fun selectSubject(subject: Subject) {
        if (subject == mutableState.value.subject) return
        saved[KEY_SUBJECT] = subject.name
        saved.remove<Int>(KEY_COUNT)
        mutableState.update { it.copy(subject = subject, error = it.loadError()) }
        refresh()
    }

    fun setCount(count: Int) {
        saved[KEY_COUNT] = count
        refresh()
    }

    /** Elle verilen süre artık soru sayısıyla değişmez. */
    fun setMinutes(minutes: Int) {
        saved[KEY_MINUTES] = minutes.coerceIn(MIN_MINUTES, MAX_MINUTES)
        refresh()
    }

    fun start() {
        val current = mutableState.value
        if (!current.canStart) return
        mutableState.update { it.copy(starting = true, error = null) }
        viewModelScope.launch { open(current) }
    }

    private suspend fun open(setup: ExamSetupState) {
        try {
            if (store.load() == null) {
                val picked = pickQuestions(gateway.candidates(setup.subject), setup.count, random)
                if (picked.isEmpty()) {
                    mutableState.update { it.copy(starting = false, error = SetupError.NO_QUESTIONS) }
                    return
                }
                store.save(newSession(setup, picked))
            }
            mutableState.update { it.copy(openExam = true) }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            report(SetupError.START, error)
        }
    }

    private fun newSession(
        setup: ExamSetupState,
        picked: List<ExamQuestion>,
    ) = ExamSession(
        examId = UUID.randomUUID().toString(),
        subject = setup.subject,
        questionIds = picked.map { it.questionId },
        startedAtMillis = clock.millis(),
        durationMinutes = setup.minutes,
    )

    private fun observeCounts() {
        countsJob?.cancel()
        countsJob =
            viewModelScope.launch {
                try {
                    gateway.savedCounts().collect {
                        counts = it
                        countsFailed = false
                        refresh()
                        clearLoadError()
                    }
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (error: Exception) {
                    countsFailed = true
                    report(SetupError.LOAD, error)
                }
            }
    }

    private fun ExamSetupState.loadError(): SetupError? = error?.takeIf { it == SetupError.LOAD }

    private fun clearLoadError() {
        if (countsFailed || sessionFailed) return
        mutableState.update { if (it.error == SetupError.LOAD) it.copy(error = null) else it }
    }

    private fun refresh() {
        val known = counts ?: return
        val subject = selectedSubject(known)
        val available = known[subject] ?: 0
        val chosen = saved.get<Int>(KEY_COUNT)
        val count = if (available == 0) 0 else chosen?.coerceIn(1, available) ?: defaultQuestionCount(available)
        val minutes = if (count == 0) 0 else saved.get<Int>(KEY_MINUTES) ?: defaultMinutes(count)
        mutableState.update {
            it.copy(loading = false, subject = subject, available = available, count = count, minutes = minutes)
        }
    }

    // İlk açılışta seçilen ders saklanır; sayılar değişince seçim kendiliğinden kaymaz.
    private fun selectedSubject(known: Map<Subject, Int>): Subject {
        saved.get<String>(KEY_SUBJECT)?.let { return Subject.valueOf(it) }
        val fullest = Subject.entries.maxBy { known[it] ?: 0 }
        if ((known[fullest] ?: 0) > 0) saved[KEY_SUBJECT] = fullest.name
        return fullest
    }

    private fun report(
        kind: SetupError,
        error: Exception,
    ) {
        Log.w("ExamSetup", "Deneme kurma hatası: $kind", error)
        mutableState.update { it.copy(loading = false, starting = false, error = kind) }
    }
}
