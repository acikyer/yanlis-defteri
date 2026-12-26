package com.yanlisdefteri.app.ui.report

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.yanlisdefteri.app.report.WeeklyReport
import com.yanlisdefteri.app.report.WeeklyReportSource
import com.yanlisdefteri.app.report.weeksAgo
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import java.time.LocalDate

private const val STOP_TIMEOUT_MILLIS = 5_000L

data class ReportListItem(
    val report: WeeklyReport,
    val weeksAgo: Int,
    val showYear: Boolean,
)

sealed interface ReportsUiState {
    data object Loading : ReportsUiState

    data object Failed : ReportsUiState

    data class Ready(
        val items: List<ReportListItem>,
    ) : ReportsUiState
}

class ReportsViewModel(
    source: WeeklyReportSource,
    private val today: () -> LocalDate,
) : ViewModel() {
    private val attempt = MutableStateFlow(0)

    val state: StateFlow<ReportsUiState> =
        source
            .loadReports(attempt, ReportsUiState.Loading, ReportsUiState.Failed) { reports ->
                ReportsUiState.Ready(reports.map(::item))
            }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), ReportsUiState.Loading)

    fun retry() {
        attempt.value++
    }

    private fun item(report: WeeklyReport): ReportListItem {
        val now = today()
        return ReportListItem(report, weeksAgo(report.weekStart, now), report.weekEnd.year != now.year)
    }
}
