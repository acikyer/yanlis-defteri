package com.yanlisdefteri.app.integration

import java.time.Clock
import java.time.Instant
import java.time.ZoneId
import java.time.ZoneOffset

class MovableClock(
    var instant: Instant = Instant.parse("2026-12-23T09:00:00Z"),
) : Clock() {
    override fun getZone(): ZoneId = ZoneOffset.UTC

    override fun withZone(zone: ZoneId): Clock = this

    override fun instant(): Instant = instant

    fun moveTo(day: String) {
        instant = Instant.parse("${day}T09:00:00Z")
    }
}
