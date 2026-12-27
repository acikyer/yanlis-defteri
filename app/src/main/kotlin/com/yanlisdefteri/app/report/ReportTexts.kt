package com.yanlisdefteri.app.report

import android.content.res.Resources
import com.yanlisdefteri.app.R
import kotlin.math.abs

/** Karnedeki büyük cümle; [weeksAgo] 0 değilse "bu/geçen hafta" denmez. */
fun summarySentence(
    resources: Resources,
    report: WeeklyReport,
    weeksAgo: Int,
): String {
    val current = weeksAgo == 0
    val week = resources.getString(if (current) R.string.report_this_week else R.string.report_that_week)
    val previous = report.previous
    return when {
        report.newMistakes == 0 && report.solvedInReview == 0 -> {
            resources.getString(R.string.report_summary_nothing, week)
        }

        previous == null -> {
            resources.getString(R.string.report_summary_first, week, report.newMistakes, report.solvedInReview)
        }

        else -> {
            comparisonSentence(resources, report, previous, current)
        }
    }
}

private fun comparisonSentence(
    resources: Resources,
    report: WeeklyReport,
    previous: WeekCounts,
    current: Boolean,
): String {
    val mistakes = report.newMistakes - previous.newMistakes
    val solved = report.solvedInReview - previous.solvedInReview
    val from = resources.getString(if (current) R.string.report_from_last_week else R.string.report_from_previous_week)
    val mistakeChange = resources.getString(R.string.report_change_mistakes, abs(mistakes), direction(resources, mistakes))
    val solvedChange = resources.getString(R.string.report_change_solved, abs(solved), direction(resources, solved))
    return when {
        mistakes == 0 && solved == 0 -> {
            val same = if (current) R.string.report_summary_same_last else R.string.report_summary_same_previous
            resources.getString(same, report.newMistakes, report.solvedInReview)
        }

        mistakes == 0 -> {
            resources.getString(R.string.report_summary_same_mistakes, from, solvedChange)
        }

        solved == 0 -> {
            resources.getString(R.string.report_summary_same_solved, from, mistakeChange)
        }

        else -> {
            resources.getString(R.string.report_summary_both, from, mistakeChange, solvedChange)
        }
    }
}

private fun direction(
    resources: Resources,
    change: Int,
): String = resources.getString(if (change > 0) R.string.report_more else R.string.report_less)

fun relativeWeekLabel(
    resources: Resources,
    weeksAgo: Int,
): String =
    when (weeksAgo) {
        0 -> resources.getString(R.string.report_this_week)
        1 -> resources.getString(R.string.report_last_week)
        else -> resources.getString(R.string.report_weeks_ago, weeksAgo)
    }

/** Karşılaştırma çubuklarının iki satır adı. */
fun comparisonLabels(
    resources: Resources,
    weeksAgo: Int,
): Pair<String, String> =
    if (weeksAgo == 0) {
        resources.getString(R.string.report_this_week) to resources.getString(R.string.report_last_week)
    } else {
        resources.getString(R.string.report_selected_week) to resources.getString(R.string.report_previous_week)
    }
