package com.yanlisdefteri.app.widget

import java.time.Clock
import java.time.LocalDate

data class WidgetSummary(
    /** Bugün hâlâ bekleyen tekrar sayısı. */
    val dueCount: Int,
    val dailyGoal: Int,
    val doneToday: Int,
    val notebookEmpty: Boolean,
)

fun interface WidgetSummarySource {
    suspend fun summary(today: LocalDate): WidgetSummary
}

/** Uygulama sınıfı bunu gerçekleyince widget gerçek sayıları gösterir. */
interface WidgetSummaryOwner {
    val widgetSummarySource: WidgetSummarySource

    /** Widget'ın bugünü uygulamanın geri kalanıyla aynı saatten gelir. */
    val clock: Clock

    /** Ekranda widget varsa defter değişimlerini izlemeye başlar. */
    fun followWidgetChanges() = Unit
}

sealed interface WidgetState {
    data class Pending(
        val due: Int,
        val goal: Int,
        val done: Int,
    ) : WidgetState

    data object NothingDue : WidgetState

    data class GoalDone(
        val done: Int,
    ) : WidgetState

    data object EmptyNotebook : WidgetState

    /** Sayılar okunamadı; widget yine de iki düğmesiyle kalır. */
    data object Unavailable : WidgetState
}

fun widgetState(summary: WidgetSummary): WidgetState =
    when {
        summary.notebookEmpty -> WidgetState.EmptyNotebook
        summary.dailyGoal > 0 && summary.doneToday >= summary.dailyGoal -> WidgetState.GoalDone(summary.doneToday)
        summary.dueCount <= 0 -> WidgetState.NothingDue
        else -> WidgetState.Pending(summary.dueCount, summary.dailyGoal, summary.doneToday.coerceAtLeast(0))
    }
