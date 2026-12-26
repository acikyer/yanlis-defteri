package com.yanlisdefteri.core.review

import com.yanlisdefteri.core.model.NotebookEntry
import java.time.LocalDate
import java.time.YearMonth

data class RepeatWarning(
    val topicId: String,
    val count: Int,
)

object RepeatedMistake {
    const val THRESHOLD = 3

    /** Bu takvim ayında en çok yinelenen konu; eşitlikte en son yanlış yapılan kazanır. */
    fun warning(
        entries: List<NotebookEntry>,
        today: LocalDate,
    ): RepeatWarning? {
        val month = YearMonth.from(today)
        return entries
            .filter { YearMonth.from(it.createdOn) == month && !it.createdOn.isAfter(today) }
            .mapNotNull { entry -> entry.topicId?.let { it to entry.createdOn } }
            .groupBy({ it.first }, { it.second })
            .filterValues { it.size >= THRESHOLD }
            .entries
            .sortedWith(
                compareByDescending<Map.Entry<String, List<LocalDate>>> { it.value.size }
                    .thenByDescending { it.value.max() }
                    .thenBy { it.key },
            ).firstOrNull()
            ?.let { RepeatWarning(it.key, it.value.size) }
    }
}
