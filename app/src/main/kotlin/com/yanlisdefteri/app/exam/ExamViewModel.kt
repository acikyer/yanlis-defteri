package com.yanlisdefteri.app.exam

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.yanlisdefteri.app.ui.reportFailure
import com.yanlisdefteri.data.db.Exam
import com.yanlisdefteri.data.db.ExamState
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

private const val TICK_MILLIS = 250L
private const val KEY_EXAM = "examId"
private const val KEY_POSITION = "position"
private const val KEY_TIME_UP = "timeUp"

// Her işlev aynı durumu yazan tek bir olay; bölmek durumu iki sınıfa dağıtırdı.
@Suppress("TooManyFunctions", "TooGenericExceptionCaught")
class ExamViewModel(
    private val saved: SavedStateHandle,
    private val source: ExamSource,
) : ViewModel() {
    private val exams = source.exams
    private val mutableState = MutableStateFlow<ExamUiState>(ExamUiState.Loading)
    val state: StateFlow<ExamUiState> = mutableState.asStateFlow()

    private var exam: Exam? = null
    private var known: Map<String, ExamQuestion> = emptyMap()
    private var loader: Job? = null
    private var ticker: Job? = null

    // İşaretler, çıkış ve kayıt sırayla yazılır; geç kalan işaret silinenin üstüne yazamaz.
    private val writes = Mutex()
    private var saving = false
    private var quitting = false
    private var blockedAttempts = 0
    private var error: ExamError? = null

    init {
        load()
    }

    fun load() {
        loader?.cancel()
        mutableState.value = ExamUiState.Loading
        loader =
            viewModelScope.launch {
                try {
                    watch()
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (failure: Exception) {
                    reportFailure(failure)
                    ticker?.cancel()
                    mutableState.value = ExamUiState.LoadFailed
                }
            }
    }

    fun select(index: Int) {
        val current = active(ExamState.RUNNING) ?: return
        val item = shown(current).getOrNull(index) ?: return
        saved[KEY_POSITION] = item.first
        publish()
    }

    fun finish() {
        val current = active(ExamState.RUNNING) ?: return
        saved[KEY_TIME_UP] = source.remainingSeconds(current.exam) == 0L
        viewModelScope.launch {
            if (!write(ExamError.STORE) { exams.stop(current.exam.id) }) saved.remove<Boolean>(KEY_TIME_UP)
        }
    }

    fun mark(
        questionId: String,
        solved: Boolean,
    ) {
        val current = active(ExamState.MARKING)?.takeUnless { saving } ?: return
        val position = current.items.firstOrNull { it.questionId == questionId }?.position ?: return
        viewModelScope.launch { write(ExamError.STORE) { exams.mark(current.exam.id, position, solved) } }
    }

    fun save() {
        val current = active(ExamState.MARKING)?.takeUnless { saving } ?: return
        saving = true
        error = null
        publish()
        viewModelScope.launch {
            var finished = false
            write(ExamError.SAVE) { finished = finishIfMarked(current.exam.id) }
            if (finished) {
                mutableState.value = ExamUiState.Saved
            } else {
                saving = false
                publish()
            }
        }
    }

    fun quit() {
        val current = exam?.takeIf { it.exam.state != ExamState.DONE } ?: return
        if (saving || quitting) return
        quitting = true
        viewModelScope.launch {
            if (write(ExamError.STORE) { discard(current.exam.id) }) {
                mutableState.value = ExamUiState.Closed
            } else {
                quitting = false
                refresh()
            }
        }
    }

    private suspend fun finishIfMarked(examId: String): Boolean {
        val fresh = exams.observe(examId).first() ?: return false
        val complete = fresh.items.none { it.solved == null }
        if (complete) {
            exams.finish(examId)
        } else {
            exam = fresh
            blockedAttempts++
        }
        return complete
    }

    // finish işaretli sonuçları yazar; bu yüzden bütün işaretler kalkmadan çağrılmaz.
    private suspend fun discard(examId: String) {
        exams.stop(examId)
        val marked =
            exams
                .observe(examId)
                .first()
                ?.items
                .orEmpty()
                .filter { it.solved != null }
        marked.forEach { exams.mark(examId, it.position, null) }
        exams.finish(examId)
    }

    private suspend fun watch() {
        val id =
            saved.get<String>(KEY_EXAM) ?: exams
                .observeActive()
                .first()
                ?.exam
                ?.id
        if (id == null) {
            mutableState.value = ExamUiState.Closed
            return
        }
        saved[KEY_EXAM] = id
        combine(exams.observe(id), source.questions) { found, questions -> found to questions }
            .collect { (found, questions) ->
                exam = found
                known = questions
                render(found)
            }
    }

    private suspend fun render(current: Exam?) {
        when {
            current == null -> {
                mutableState.value = ExamUiState.Closed
            }

            current.exam.state == ExamState.DONE -> {
                ticker?.cancel()
                mutableState.value = outcome(current)
            }

            current.items.isEmpty() && !quitting -> {
                writes.withLock { discard(current.exam.id) }
            }

            else -> {
                refresh()
            }
        }
    }

    private fun outcome(done: Exam): ExamUiState =
        when {
            done.items.isEmpty() -> ExamUiState.AllDeleted
            done.items.any { it.solved != null } -> ExamUiState.Saved
            else -> ExamUiState.Closed
        }

    private fun refresh() {
        publish()
        if (active(ExamState.RUNNING) == null || ticker?.isActive == true) return
        // Tembel başlatma: ilk tik, iş atanmadan çalışıp ikinci bir sayaç açmasın.
        ticker = viewModelScope.launch(start = CoroutineStart.LAZY) { tick() }.also { it.start() }
    }

    private suspend fun tick() {
        var running = active(ExamState.RUNNING)
        while (running != null) {
            if (source.remainingSeconds(running.exam) > 0) publish() else write(ExamError.STORE) { exams.expire() }
            delay(TICK_MILLIS)
            running = active(ExamState.RUNNING)
        }
    }

    private suspend fun write(
        kind: ExamError,
        block: suspend () -> Unit,
    ): Boolean =
        try {
            writes.withLock { block() }
            if (error == kind) {
                error = null
                publish()
            }
            true
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (failure: Exception) {
            reportFailure(failure)
            error = kind
            publish()
            false
        }

    private fun active(state: ExamState): Exam? = exam?.takeIf { it.exam.state == state && !quitting }

    /** Depodaki sıra numarası ile soru; silinenler arada boşluk bırakır. */
    private fun shown(current: Exam): List<Pair<Int, ExamQuestion>> =
        current.ordered.mapNotNull { item -> known[item.questionId]?.let { item.position to it } }

    private fun publish() {
        val current = exam?.takeIf { it.exam.state != ExamState.DONE && !quitting } ?: return
        val items = shown(current)
        if (items.isEmpty()) return
        mutableState.value =
            if (current.exam.state == ExamState.RUNNING) solving(current, items) else marking(current, items)
    }

    private fun solving(
        current: Exam,
        items: List<Pair<Int, ExamQuestion>>,
    ): ExamUiState.Solving {
        val wanted = saved.get<Int>(KEY_POSITION) ?: 0
        val index = items.indexOfFirst { it.first >= wanted }
        return ExamUiState.Solving(
            subject = current.exam.subject,
            questions = items.map { it.second },
            position = if (index < 0) items.lastIndex else index,
            remainingSeconds = source.remainingSeconds(current.exam),
            totalMinutes = (current.exam.durationSeconds / SECONDS_PER_MINUTE).toInt(),
            error = error,
        )
    }

    private fun marking(
        current: Exam,
        items: List<Pair<Int, ExamQuestion>>,
    ): ExamUiState.Marking {
        // Erken bitirme bilinmiyorsa kalan süreye bir kez bakılır; depo bunu yalnız süren deneme için hesaplar.
        val timeUp =
            saved.get<Boolean>(KEY_TIME_UP)
                ?: (source.remainingSeconds(current.exam.copy(state = ExamState.RUNNING)) == 0L)
        saved[KEY_TIME_UP] = timeUp
        return ExamUiState.Marking(
            questions = items.map { it.second },
            marks = current.items.mapNotNull { item -> item.solved?.let { item.questionId to it } }.toMap(),
            timeUp = timeUp,
            saving = saving,
            error = error,
            blockedAttempts = blockedAttempts,
        )
    }
}
