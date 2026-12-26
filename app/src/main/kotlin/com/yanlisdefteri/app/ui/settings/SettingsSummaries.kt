package com.yanlisdefteri.app.ui.settings

import android.util.Log
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.yanlisdefteri.app.R
import com.yanlisdefteri.app.paper.PaperSettings
import com.yanlisdefteri.app.report.WeeklyReport
import com.yanlisdefteri.app.report.WeeklyReportSource
import com.yanlisdefteri.app.review.ReviewSettings
import com.yanlisdefteri.core.sheet.SheetLayout
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.temporal.TemporalAdjusters
import java.util.Locale

private const val TAG = "SettingsSummaries"
private val ReminderFormat = DateTimeFormatter.ofPattern("HH.mm", Locale.ROOT)

/** Satır alt yazılarının kaynakları; okunamayan satır alt yazısız kalır. */
class SettingsSummarySources(
    private val paper: Flow<PaperSettings>,
    private val review: Flow<ReviewSettings>,
    private val reports: WeeklyReportSource,
    private val today: () -> LocalDate,
) {
    internal fun paperSettings(): Flow<PaperSettings?> = paper.orNothing()

    internal fun reviewSettings(): Flow<ReviewSettings?> = review.orNothing()

    /** Son tamamlanmış haftanın son günü. */
    internal fun lastReportDay(): Flow<LocalDate?> = reports.reports().map(::lastCompletedDay).orNothing()

    internal fun currentDay(): LocalDate = today()

    private fun lastCompletedDay(all: List<WeeklyReport>): LocalDate? {
        val thisWeek = today().with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
        return all.firstOrNull { it.weekStart < thisWeek }?.weekEnd
    }

    private fun <T> Flow<T?>.orNothing(): Flow<T?> =
        catch { error ->
            Log.w(TAG, "Ayar satırı özeti okunamadı", error)
            emit(null)
        }
}

@Composable
internal fun settingsSubtitles(sources: SettingsSummarySources): SettingsSubtitles {
    val paper by remember(sources) { sources.paperSettings() }.collectAsStateWithLifecycle(null)
    val review by remember(sources) { sources.reviewSettings() }.collectAsStateWithLifecycle(null)
    val reportDay by remember(sources) { sources.lastReportDay() }.collectAsStateWithLifecycle(null)
    return SettingsSubtitles(
        layout = paper?.let { layoutSummary(it) },
        goal = review?.let { goalSummary(it) },
        reports = reportDay?.let { stringResource(R.string.settings_last_report, formatDay(it, sources.currentDay())) },
    )
}

@Composable
private fun layoutSummary(settings: PaperSettings): String {
    val layout =
        when (settings.layout) {
            SheetLayout.TWO_COLUMN -> R.string.paper_template_two_columns
            SheetLayout.SOLUTION_SPACE -> R.string.paper_template_solution_space
            SheetLayout.CUTOUT -> R.string.paper_template_cut_cards
        }
    val summary = if (settings.showQrCode) R.string.settings_layout_qr_on else R.string.settings_layout_qr_off
    return stringResource(summary, stringResource(layout))
}

@Composable
private fun goalSummary(settings: ReviewSettings): String =
    if (settings.reminderEnabled) {
        val time = settings.reminderTime.format(ReminderFormat)
        stringResource(R.string.settings_goal_reminder, settings.dailyGoal, time)
    } else {
        stringResource(R.string.settings_goal_no_reminder, settings.dailyGoal)
    }
