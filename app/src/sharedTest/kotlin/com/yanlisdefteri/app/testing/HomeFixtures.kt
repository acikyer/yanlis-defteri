package com.yanlisdefteri.app.testing

import com.yanlisdefteri.app.ui.home.HomeSource
import com.yanlisdefteri.app.ui.home.HomeSummary
import com.yanlisdefteri.app.ui.home.ProcessingProgress
import com.yanlisdefteri.app.ui.home.RepeatedMistake
import kotlinx.coroutines.flow.MutableStateFlow
import java.io.IOException

val fullSummary =
    HomeSummary(
        savedCount = 48,
        draftCount = 8,
        processing = ProcessingProgress(done = 6, total = 10),
        dueToday = 6,
        dailyGoal = 10,
        doneToday = 4,
        repeatedMistake = RepeatedMistake("probability", "Olasılık", 5),
    )

val emptySummary = HomeSummary(0, 0, null, 0, 10, 0, null)

class FakeHomeSource(
    initial: HomeSummary,
) : HomeSource {
    override val summary = MutableStateFlow(initial)
    val dismissals = mutableListOf<String>()
    var dismissError: IOException? = null

    override suspend fun dismissCorruptDatabase(seenCopy: String) {
        dismissError?.let { throw it }
        dismissals += seenCopy
        summary.value = summary.value.copy(corruptCopy = null)
    }
}
