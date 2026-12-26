package com.yanlisdefteri.app.ui.report

import android.content.Intent
import android.net.Uri
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.yanlisdefteri.app.R
import com.yanlisdefteri.app.report.ReportExporter
import com.yanlisdefteri.app.report.WeeklyReport
import com.yanlisdefteri.app.report.WeeklyReportSource
import com.yanlisdefteri.app.report.weeksAgo
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.LocalDate

private const val TAG = "Reports"
private const val STOP_TIMEOUT_MILLIS = 5_000L

sealed interface ReportContent {
    data object Loading : ReportContent

    data object Failed : ReportContent

    data object NotFound : ReportContent

    data class Ready(
        val report: WeeklyReport,
        val weeksAgo: Int,
    ) : ReportContent
}

data class ExportStatus(
    val busy: Boolean = false,
    val message: Int? = null,
    /** [message] içindeki dosya adı. */
    val fileName: String? = null,
    val share: Intent? = null,
)

data class ReportUiState(
    val content: ReportContent = ReportContent.Loading,
    val export: ExportStatus = ExportStatus(),
)

class ReportViewModel(
    private val weekStart: LocalDate?,
    private val source: WeeklyReportSource,
    private val exporter: ReportExporter,
    private val today: () -> LocalDate,
) : ViewModel() {
    private val attempt = MutableStateFlow(0)
    private val export = MutableStateFlow(ExportStatus())

    private val content =
        source.loadReports<ReportContent>(attempt, ReportContent.Loading, ReportContent.Failed) { reports ->
            val report = reports.find { it.weekStart == weekStart }
            if (report == null) ReportContent.NotFound else ReportContent.Ready(report, weeksAgo(report.weekStart, today()))
        }

    val state: StateFlow<ReportUiState> =
        combine(content, export, ::ReportUiState)
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), ReportUiState())

    fun retry() {
        attempt.value++
    }

    fun save(target: Uri) =
        run(R.string.report_save_failed) {
            val name = exporter.save(target, today(), ::currentReport)
            val message = if (name == null) R.string.report_saved else R.string.report_saved_as
            ExportStatus(message = message, fileName = name)
        }

    fun share() =
        run(R.string.report_share_failed) {
            ExportStatus(share = exporter.shareIntent(currentReport(), today()))
        }

    fun onShareLaunched() = export.update { it.copy(share = null) }

    fun showMessage(message: Int) = export.update { it.copy(message = message) }

    // Süreç yeniden kurulduysa dosya seçicinin sonucu ekran yüklenmeden gelebilir.
    private suspend fun currentReport(): WeeklyReport = source.reports().first().first { it.weekStart == weekStart }

    // Dosya, yazı tipi ve sağlayıcı hataları farklı türlerde gelir; hepsi kullanıcıya söylenir.
    @Suppress("TooGenericExceptionCaught")
    private fun run(
        failure: Int,
        action: suspend () -> ExportStatus,
    ) {
        if (export.value.busy) return
        export.value = ExportStatus(busy = true)
        viewModelScope.launch {
            export.value =
                try {
                    action()
                } catch (error: CancellationException) {
                    throw error
                } catch (error: Exception) {
                    Log.e(TAG, "PDF işlemi başarısız", error)
                    ExportStatus(message = failure)
                }
        }
    }
}
