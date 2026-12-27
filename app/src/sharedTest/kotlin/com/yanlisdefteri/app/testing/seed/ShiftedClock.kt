package com.yanlisdefteri.app.testing.seed

import java.time.Clock
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId

private const val LAST_SAFE_HOUR = 23

/** Gerçek saat gibi ilerler; geçmiş tarihli kayıt yazılırken güne kaydırılır. */
class ShiftedClock : Clock() {
    // Gece yarısına yakın başlayan test gün değiştirmesin diye saat baştan bir saat geride tutulur.
    private val base: Duration =
        if (LocalTime.now().hour >= LAST_SAFE_HOUR) Duration.ofHours(-1) else Duration.ZERO

    @Volatile
    private var shift: Duration = base

    override fun getZone(): ZoneId = ZoneId.systemDefault()

    override fun withZone(zone: ZoneId): Clock = system(zone)

    override fun instant(): Instant = Instant.now().plus(shift)

<<<<<<< HEAD
    fun moveTo(day: LocalDate) {
        shift = Duration.between(Instant.now(), day.atTime(LocalTime.NOON).atZone(zone).toInstant())
    }

=======
>>>>>>> origin/main
    /** [block] süresince saat [day] gününün öğlesini gösterir. */
    suspend fun <T> on(
        day: LocalDate,
        block: suspend () -> T,
    ): T {
<<<<<<< HEAD
        moveTo(day)
=======
        shift = Duration.between(Instant.now(), day.atTime(LocalTime.NOON).atZone(zone).toInstant())
>>>>>>> origin/main
        return try {
            block()
        } finally {
            shift = base
        }
    }
}
