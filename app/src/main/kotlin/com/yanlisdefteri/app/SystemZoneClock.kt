package com.yanlisdefteri.app

import java.time.Clock
import java.time.Instant
import java.time.ZoneId

/** Saat dilimi uygulama açıkken değişebildiği için her soruşta yeniden okunur. */
class SystemZoneClock : Clock() {
    override fun getZone(): ZoneId = ZoneId.systemDefault()

    override fun withZone(zone: ZoneId): Clock = system(zone)

    override fun instant(): Instant = Instant.now()
}
