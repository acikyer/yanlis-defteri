package com.yanlisdefteri.app.processing

import android.content.Context
import androidx.core.content.edit
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow

private const val KEY = "latest"

/** Etiketin neden hâlâ beklediği. */
enum class LabelProblem { OFFLINE, REJECTED, SERVER, UNREADABLE }

/** Son etiketleme yanıtındaki sorun; başarılı yanıt siler. */
interface LabelProblemStore {
    val latest: Flow<LabelProblem?>

    fun record(outcome: VisionOutcome<*>)

    fun clear()
}

private fun VisionOutcome<*>.problem(): LabelProblem? =
    when (this) {
        is VisionOutcome.Success, VisionOutcome.NotConfigured -> null

        VisionOutcome.Offline -> LabelProblem.OFFLINE

        VisionOutcome.Rejected -> LabelProblem.REJECTED

        VisionOutcome.Temporary -> LabelProblem.SERVER

        // Tek isteğin reddi de modelin yanıt verememesidir; kullanıcı modele bakmalı.
        VisionOutcome.Unreadable, VisionOutcome.Refused -> LabelProblem.UNREADABLE
    }

/** Süreç ölse de neden ekranda kalır. */
internal class PreferencesLabelProblemStore(
    private val context: Context,
) : LabelProblemStore {
    private val preferences by lazy { context.getSharedPreferences("label_problem", Context.MODE_PRIVATE) }
    private val state by lazy {
        val stored = preferences.getString(KEY, null)
        MutableStateFlow(LabelProblem.entries.firstOrNull { it.name == stored })
    }

    override val latest: Flow<LabelProblem?> = flow { emitAll(state) }

    override fun record(outcome: VisionOutcome<*>) = write(outcome.problem())

    override fun clear() = write(null)

    @Synchronized
    private fun write(problem: LabelProblem?) {
        preferences.edit { putString(KEY, problem?.name) }
        state.value = problem
    }
}
