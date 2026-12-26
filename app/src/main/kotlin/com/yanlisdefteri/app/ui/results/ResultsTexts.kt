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

@get:StringRes
val FailureReason.title: Int
    get() =
        when (this) {
            FailureReason.BLURRY -> R.string.results_reason_blurry
            FailureReason.GLARE -> R.string.results_reason_glare
            FailureReason.LOW_RESOLUTION -> R.string.results_reason_resolution
            FailureReason.EDGE_CUT -> R.string.results_reason_edge
            FailureReason.COVERED -> R.string.results_reason_covered
            FailureReason.UNREADABLE_FILE -> R.string.results_reason_unreadable
            FailureReason.PROCESSING_ERROR -> R.string.results_reason_processing
        }

@get:StringRes
val FailureReason.description: Int
    get() =
        when (this) {
            FailureReason.BLURRY -> R.string.results_reason_blurry_detail
            FailureReason.GLARE -> R.string.results_reason_glare_detail
            FailureReason.LOW_RESOLUTION -> R.string.results_reason_resolution_detail
            FailureReason.EDGE_CUT -> R.string.results_reason_edge_detail
            FailureReason.COVERED -> R.string.results_reason_covered_detail
            FailureReason.UNREADABLE_FILE -> R.string.results_reason_unreadable_detail
            FailureReason.PROCESSING_ERROR -> R.string.results_reason_processing_detail
        }
