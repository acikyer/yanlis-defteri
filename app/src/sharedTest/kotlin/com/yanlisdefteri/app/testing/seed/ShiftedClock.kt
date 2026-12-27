package com.yanlisdefteri.app.testing.seed

import java.time.Clock
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId

/** Gerçek saattir; yalnız geçmiş tarihli kayıt yazılırken kaydırılır. */
class ShiftedClock : Clock() {
    @Volatile
    private var shift: Duration = Duration.ZERO

    override fun getZone(): ZoneId = ZoneId.systemDefault()

    override fun withZone(zone: ZoneId): Clock = system(zone)

    override fun instant(): Instant = Instant.now().plus(shift)

    /** [block] süresince saat [day] gününün öğlesini gösterir. */
    suspend fun <T> on(
        day: LocalDate,
        block: suspend () -> T,
    ): T {
        shift = Duration.between(Instant.now(), day.atTime(LocalTime.NOON).atZone(zone).toInstant())
        return try {
            block()
        } finally {
            shift = Duration.ZERO
        }
    }
}
