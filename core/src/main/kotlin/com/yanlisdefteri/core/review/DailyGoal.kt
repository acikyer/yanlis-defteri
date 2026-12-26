package com.yanlisdefteri.core.review

object DailyGoal {
    fun remainingToday(
        pending: Int,
        goal: Int,
        doneToday: Int,
    ): Int = minOf(pending, goal - doneToday).coerceAtLeast(0)
}
