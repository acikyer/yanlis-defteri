package com.yanlisdefteri.app.time

import java.time.Clock
import java.time.Instant
import java.time.ZoneId

/** [Clock.systemDefaultZone] dilimi kurulduğu anda dondurur; bu saat her okumada güncel dilimi alır. */
class SystemZoneClock : Clock() {
    override fun getZone(): ZoneId = ZoneId.systemDefault()

    override fun withZone(zone: ZoneId): Clock = system(zone)

    override fun instant(): Instant = Instant.now()
}
