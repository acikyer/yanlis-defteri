package com.yanlisdefteri.app.ui

import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flow
import java.time.Clock
import java.time.Duration
import java.time.LocalDate

private const val MAX_WAIT_MS = 60_000L

/** Bugünü verir ve gün dönünce yenisini yayar. */
fun todayFlow(clock: Clock): Flow<LocalDate> =
    flow {
        while (true) {
            val today = LocalDate.now(clock)
            emit(today)
            val midnight = today.plusDays(1).atStartOfDay(clock.zone).toInstant()
            val remaining = Duration.between(clock.instant(), midnight).toMillis()
            // Uyku sırasında delay saymaz ve saat elle değişebilir; bu yüzden en çok bir dakika beklenir.
            delay(remaining.coerceIn(1L, MAX_WAIT_MS))
        }
    }.distinctUntilChanged()
