package com.yanlisdefteri.app.ui.tagging

import android.content.SharedPreferences
import androidx.core.content.edit
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.withContext

/** Kullanıcının kaydettiği taslaklar; veritabanında bunu tutan alan yok. */
internal class SavedDrafts(
    private val preferences: SharedPreferences,
    private val io: CoroutineDispatcher,
) {
    private val revision = MutableStateFlow(0)
    val changes: StateFlow<Int> = revision

    operator fun contains(questionId: String): Boolean = preferences.contains(questionId)

    suspend fun add(questionId: String) = write { putBoolean(questionId, true) }

    suspend fun remove(questionId: String) = write { remove(questionId) }

    private suspend fun write(change: SharedPreferences.Editor.() -> Unit) =
        withContext(io) {
            preferences.edit(commit = true, action = change)
            revision.update { it + 1 }
        }
}
