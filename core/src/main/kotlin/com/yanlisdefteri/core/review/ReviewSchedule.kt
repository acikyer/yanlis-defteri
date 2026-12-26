package com.yanlisdefteri.core.review

import java.time.LocalDate

/** [nextDue] null ise soru artık tekrara gelmez. */
data class ReviewState(
    val streak: Int,
    val nextDue: LocalDate?,
    val lastSolvedOn: LocalDate? = null,
) {
    val learned: Boolean get() = streak >= ReviewSchedule.LEARNED_STREAK

    fun isDue(today: LocalDate): Boolean = nextDue != null && !nextDue.isAfter(today)
}

object ReviewSchedule {
    private const val DAY = 1L
    private const val THREE_DAYS = 3L
    private const val WEEK = 7L
    private const val TWO_WEEKS = 14L
    private const val MONTH = 30L

    val intervalsInDays: List<Long> = listOf(DAY, THREE_DAYS, WEEK, TWO_WEEKS, MONTH)
    const val LEARNED_STREAK = 3

    fun initial(createdOn: LocalDate): ReviewState = ReviewState(0, createdOn.plusDays(intervalsInDays.first()))

    fun answer(
        state: ReviewState,
        solved: Boolean,
        on: LocalDate,
    ): ReviewState {
        val streak = minOf(state.streak + 1, intervalsInDays.size)
        return when {
            !solved -> ReviewState(0, on.plusDays(intervalsInDays.first()), state.lastSolvedOn)

            // aynı gün yinelenen çözüm öğrenme sayılmaz
            state.lastSolvedOn == on -> state

            else -> ReviewState(streak, intervalsInDays.getOrNull(streak)?.let { on.plusDays(it) }, on)
        }
    }
}
