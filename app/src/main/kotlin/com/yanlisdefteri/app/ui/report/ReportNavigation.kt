package com.yanlisdefteri.app.ui.report

import android.content.ActivityNotFoundException
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts.CreateDocument
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import androidx.navigation.toRoute
import com.yanlisdefteri.app.R
import com.yanlisdefteri.app.report.ReportExporter
import com.yanlisdefteri.app.report.WeeklyReportSource
import com.yanlisdefteri.app.report.reportFileName
import kotlinx.serialization.Serializable
import java.time.LocalDate
import java.time.format.DateTimeParseException

@Serializable
data object ReportsRoute

@Serializable
data class ReportRoute(
    /** Haftanın pazartesisi, ISO biçiminde. */
    val weekStart: String,
)

class ReportDependencies(
    val source: WeeklyReportSource,
    val exporter: ReportExporter,
    val today: () -> LocalDate = LocalDate::now,
)

fun NavGraphBuilder.reportGraph(
    dependencies: ReportDependencies,
    onBack: (entryId: String) -> Unit,
    onOpenReport: (ReportRoute) -> Unit,
    onTopicClick: (String) -> Unit,
) {
    composable<ReportsRoute> { entry ->
        val model: ReportsViewModel =
            viewModel(factory = viewModelFactory { initializer { ReportsViewModel(dependencies.source, dependencies.today) } })
        val state by model.state.collectAsStateWithLifecycle()
        ReportsScreen(state, { onBack(entry.id) }, onOpen = { onOpenReport(ReportRoute(it.toString())) }, onRetry = model::retry)
    }
    composable<ReportRoute> { entry ->
        val weekStart = parseWeek(entry.toRoute<ReportRoute>().weekStart)
        val model: ReportViewModel =
            viewModel(
                factory =
                    viewModelFactory {
                        initializer {
                            ReportViewModel(weekStart, dependencies.source, dependencies.exporter, dependencies.today)
                        }
                    },
            )
        ReportDestination(model, { onBack(entry.id) }, onTopicClick)
    }
}

// Bozuk rota metni çökme yerine "karne bulunamadı" gösterir.
private fun parseWeek(text: String): LocalDate? =
    try {
        LocalDate.parse(text)
    } catch (error: DateTimeParseException) {
        android.util.Log.w("Reports", "Geçersiz hafta: $text", error)
        null
    }

@Composable
internal fun ReportDestination(
    model: ReportViewModel,
    onBack: () -> Unit,
    onTopicClick: (String) -> Unit,
) {
    val state by model.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val picker =
        rememberLauncherForActivityResult(CreateDocument("application/pdf")) { target ->
            if (target != null) model.save(target)
        }
    val share = state.export.share
    LaunchedEffect(share) {
        if (share != null) {
            try {
                context.startActivity(share)
            } catch (error: ActivityNotFoundException) {
                android.util.Log.w("Reports", "Paylaşım penceresi açılamadı", error)
                model.showMessage(R.string.report_no_share_app)
            }
            model.onShareLaunched()
        }
    }
    val actions =
        ReportActions(
            onBack = onBack,
            onShare = model::share,
            onMakePdf = {
                val ready = state.content as? ReportContent.Ready
                if (ready != null) {
                    try {
                        picker.launch(reportFileName(ready.report))
                    } catch (error: ActivityNotFoundException) {
                        android.util.Log.w("Reports", "Dosya seçici açılamadı", error)
                        model.showMessage(R.string.report_no_file_app)
                    }
                }
            },
            onTopicClick = onTopicClick,
            onRetry = model::retry,
        )
    ReportScreen(state, actions)
}
