package com.yanlisdefteri.app.ui.report

import android.util.Log
import com.yanlisdefteri.app.report.WeeklyReport
import com.yanlisdefteri.app.report.WeeklyReportSource
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart

private const val TAG = "Reports"

/** [attempt] değiştikçe kaynak yeniden dinlenir; okuma hatası [failed] olur. */
@OptIn(ExperimentalCoroutinesApi::class)
internal fun <T> WeeklyReportSource.loadReports(
    attempt: Flow<Int>,
    loading: T,
    failed: T,
    transform: (List<WeeklyReport>) -> T,
): Flow<T> =
    attempt.flatMapLatest {
        reports()
            .map(transform)
            .onStart { emit(loading) }
            .catch { error ->
                Log.e(TAG, "Karneler okunamadı", error)
                emit(failed)
            }
    }
