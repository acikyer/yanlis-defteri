package com.yanlisdefteri.app.review

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalTime

private const val KEY_GOAL = "goal"
private const val KEY_ENABLED = "enabled"
private const val KEY_TIME = "time"
private const val MAX_GOAL = 50
internal val GOAL_RANGE = 1..MAX_GOAL

sealed interface ReviewSettingsState {
    data object Loading : ReviewSettingsState

    data object LoadError : ReviewSettingsState

    data class Editing(
        val draft: ReviewSettings,
        val saving: Boolean = false,
        val saveFailed: Boolean = false,
        val reminderFailed: Boolean = false,
        val saved: Boolean = false,
    ) : ReviewSettingsState
}

private suspend fun write(
    idle: ReviewSettingsState.Editing,
    gateway: ReviewSettingsGateway,
    rescheduleReminder: suspend () -> Unit,
): ReviewSettingsState.Editing =
    when {
        attempt("Tekrar ayarını kaydetme") { gateway.save(idle.draft) } == null -> idle.copy(saveFailed = true)
        attempt("Tekrar bildirimini kurma") { rescheduleReminder() } == null -> idle.copy(reminderFailed = true)
        else -> idle.copy(saving = true, saved = true)
    }

class ReviewSettingsViewModel(
    private val handle: SavedStateHandle,
    private val gateway: ReviewSettingsGateway,
    private val rescheduleReminder: suspend () -> Unit,
) : ViewModel() {
    private val mutableState = MutableStateFlow<ReviewSettingsState>(ReviewSettingsState.Loading)
    val state: StateFlow<ReviewSettingsState> = mutableState.asStateFlow()

    // İzin penceresi süreç ölümünü atlatır; sonucu taslak okunmadan gelebilir.
    private var pendingEnabled: Boolean? = null
    private var pendingSave = false

    init {
        load()
    }

    fun retry() {
        if (mutableState.value != ReviewSettingsState.LoadError) return
        mutableState.value = ReviewSettingsState.Loading
        load()
    }

    fun setGoal(goal: Int) = edit { it.copy(dailyGoal = goal.coerceIn(GOAL_RANGE)) }

    fun setReminderEnabled(enabled: Boolean) {
        if (mutableState.value == ReviewSettingsState.Loading) pendingEnabled = enabled
        edit { it.copy(reminderEnabled = enabled) }
    }

    fun setReminderTime(time: LocalTime) = edit { it.copy(reminderTime = time) }

    fun save() {
        if (mutableState.value == ReviewSettingsState.Loading) pendingSave = true
        val current = mutableState.value as? ReviewSettingsState.Editing ?: return
        if (current.saving) return
        val idle = current.copy(saveFailed = false, reminderFailed = false)
        mutableState.value = idle.copy(saving = true)
        viewModelScope.launch {
            // Kayıt ile zamanlayıcı geri tuşuyla yarım kalmasın.
            mutableState.value = withContext(NonCancellable) { write(idle, gateway, rescheduleReminder) }
        }
    }

    private fun load() {
        viewModelScope.launch {
            val draft = attempt("Tekrar ayarını okuma") { restored() ?: gateway.settings.first().also(::remember) }
            mutableState.value = draft?.let { ReviewSettingsState.Editing(it) } ?: ReviewSettingsState.LoadError
            if (draft != null) applyPending()
        }
    }

    private fun applyPending() {
        pendingEnabled?.let(::setReminderEnabled)
        pendingEnabled = null
        if (pendingSave) save()
        pendingSave = false
    }

    private fun edit(change: (ReviewSettings) -> ReviewSettings) {
        val current = mutableState.value as? ReviewSettingsState.Editing ?: return
        if (current.saving) return
        val draft = change(current.draft)
        remember(draft)
        mutableState.value = current.copy(draft = draft, saveFailed = false, reminderFailed = false)
    }

    private fun remember(draft: ReviewSettings) {
        handle[KEY_GOAL] = draft.dailyGoal
        handle[KEY_ENABLED] = draft.reminderEnabled
        handle[KEY_TIME] = draft.reminderTime.toSecondOfDay()
    }

    private fun restored(): ReviewSettings? =
        handle.get<Int>(KEY_GOAL)?.let { goal ->
            val seconds: Int = checkNotNull(handle[KEY_TIME])
            ReviewSettings(goal, handle[KEY_ENABLED] ?: false, LocalTime.ofSecondOfDay(seconds.toLong()))
        }
}
