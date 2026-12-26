package com.yanlisdefteri.app.time

import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flow
import java.time.Clock
import java.time.LocalDate

// delay telefon uyurken ilerlemez; gece yarısına kadar tek bekleme yerine sık bakılır.
private const val CHECK_MILLIS = 60_000L

/** Bugünü verir; gün dönünce ya da saat değişince yenisini yayar. */
fun currentDays(
    clock: Clock,
    checkMillis: Long = CHECK_MILLIS,
): Flow<LocalDate> =
    flow {
        while (true) {
            emit(LocalDate.now(clock))
            delay(checkMillis)
        }
    }.distinctUntilChanged()
