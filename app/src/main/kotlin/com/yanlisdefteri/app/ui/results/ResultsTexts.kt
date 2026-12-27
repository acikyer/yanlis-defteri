package com.yanlisdefteri.app.ui.results

import android.content.res.Resources
import androidx.annotation.StringRes
import com.yanlisdefteri.app.R
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

private val turkish = Locale.forLanguageTag("tr-TR")
private val dayFormat = DateTimeFormatter.ofPattern("d MMMM", turkish)
private val dayYearFormat = DateTimeFormatter.ofPattern("d MMMM yyyy", turkish)

/** "Bugün", "12 Aralık" ya da başka yılsa "12 Aralık 2025". */
fun dayText(
    resources: Resources,
    date: LocalDate,
    today: LocalDate,
): String =
    when {
        date == today -> resources.getString(R.string.results_today)
        date.year == today.year -> dayFormat.format(date)
        else -> dayYearFormat.format(date)
    }

fun addedText(
    resources: Resources,
    date: LocalDate,
    today: LocalDate,
): String =
    when {
        date == today -> {
            resources.getString(R.string.results_added_today)
        }

        // Bulunma eki aya göre değiştiği için aylar hazır ekli tutulur.
        date.year == today.year -> {
            resources.getString(
                R.string.results_added_this_year,
                date.dayOfMonth,
                resources.getStringArray(R.array.results_months_locative)[date.monthValue - 1],
            )
        }

        else -> {
            resources.getString(R.string.results_added_on, dayYearFormat.format(date))
        }
    }

/** Aynı soru uyarısının cümlesi, eşlerin defterde olup olmamasına göre değişir. */
internal enum class TwinKind(
    @param:StringRes val row: Int,
    @param:StringRes val confirm: Int,
) {
    SAVED(R.string.results_duplicate_row, R.string.results_confirm_message),
    DRAFT(R.string.results_duplicate_row_draft, R.string.results_confirm_message_draft),
    MIXED(R.string.results_duplicate_row_mixed, R.string.results_confirm_message_mixed),
}

/** [drafts] bütün taslaklardır; eşi aralarında olan henüz deftere girmemiştir. */
internal fun twinKind(drafts: List<DraftQuestion>): TwinKind {
    val ids = drafts.mapTo(mutableSetOf()) { it.id }
    val twinsAreDrafts = drafts.mapNotNull { it.duplicateOf }.map { it in ids }.toSet()
    return when {
        twinsAreDrafts.size > 1 -> TwinKind.MIXED
        true in twinsAreDrafts -> TwinKind.DRAFT
        else -> TwinKind.SAVED
    }
}

fun reviewText(
    resources: Resources,
    reviewCount: Int,
    failedCount: Int,
): String {
    if (reviewCount <= 0) return resources.getString(R.string.results_review_never)
    val failed = failedCount.coerceIn(0, reviewCount)
    val outcome =
        when (failed) {
            0 -> {
                allOutcome(reviewCount, R.string.results_solved_once, R.string.results_solved_both, R.string.results_solved_all)
            }

            reviewCount -> {
                allOutcome(reviewCount, R.string.results_failed_once, R.string.results_failed_both, R.string.results_failed_all)
            }

            else -> {
                R.string.results_failed_some
            }
        }
    return resources.getString(R.string.results_review_summary, reviewCount, resources.getString(outcome, failed))
}

@StringRes
private fun allOutcome(
    reviewCount: Int,
    @StringRes once: Int,
    @StringRes both: Int,
    @StringRes all: Int,
): Int =
    when (reviewCount) {
        1 -> once
        2 -> both
        else -> all
    }
