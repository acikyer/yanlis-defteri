package com.yanlisdefteri.app.processing

import android.content.Context
import androidx.core.content.edit
import com.yanlisdefteri.app.processing.work.hasPending
import com.yanlisdefteri.core.ai.PhotoAnalysis
import com.yanlisdefteri.data.question.TagQueue
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow

private const val KEY = "latest"
private val disprovedByAnswer = setOf(LabelProblem.OFFLINE, LabelProblem.REJECTED)

/** Etiketin neden hâlâ beklediği. */
enum class LabelProblem { OFFLINE, REJECTED, SERVER, UNREADABLE }

/** Son etiketleme yanıtındaki sorun; bekleyen soru kalmayınca silinir. */
interface LabelProblemStore {
    val latest: Flow<LabelProblem?>

    /** İstek başlamadan alınır. */
    val generation: Int

    /** [clear] öncesinde başlayan isteğin sonucu yazılmaz. */
    fun record(
        outcome: VisionOutcome<*>,
        generation: Int,
    )

    /** Bağlantı ayarı değişti. */
    fun clear()

    fun forget()
}

internal suspend fun LabelProblemStore.forgetUnlessWaiting(tags: TagQueue) {
    if (!tags.hasPending()) forget()
}

private fun VisionOutcome.Success<*>.hasQuestion(): Boolean = (value as? PhotoAnalysis)?.questions?.isNotEmpty() == true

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

    @Volatile
    override var generation = 0
        private set

    @Synchronized
    override fun record(
        outcome: VisionOutcome<*>,
        generation: Int,
    ) {
        if (generation != this.generation) return
        if (outcome !is VisionOutcome.Success) {
            write(outcome.problem())
        } else if (outcome.hasQuestion() && state.value in disprovedByAnswer) {
            // Yanıt gelmesi yalnız ulaşılamama ve reddi çürütür; öbür nedenler koşu sonuna kadar kalır.
            write(null)
        }
    }

    @Synchronized
    override fun clear() {
        generation++
        write(null)
    }

    @Synchronized
    override fun forget() = write(null)

    private fun write(problem: LabelProblem?) {
        preferences.edit { putString(KEY, problem?.name) }
        state.value = problem
    }
}
