package com.yanlisdefteri.core.qr

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test
import java.util.UUID

class QrPayloadTest {
    @Test
    fun roundTrips() {
        val id = UUID.randomUUID().toString()
        assertEquals(QrScan.Question(id), QrPayload.decode(QrPayload.encode(id)))
        assertEquals(QrScan.Question("42"), QrPayload.decode("yanlisdefteri:q1:42"))
    }

    @Test
    fun rejectsForeignCodes() {
        val foreign =
            listOf(
                "",
                "https://example.com",
                "yanlisdefteri:q1:",
                "yanlisdefteri:q1:a b",
                "yanlisdefteri:q0:1",
                "yanlisdefteri:qx:1",
                "yanlisdefteri:q1:${"a".repeat(65)}",
                "xyanlisdefteri:q1:1",
            )
        foreign.forEach { assertEquals(it, QrScan.Foreign, QrPayload.decode(it)) }
    }

    @Test
    fun reportsNewerVersion() {
        assertEquals(QrScan.NewerVersion, QrPayload.decode("yanlisdefteri:q2:abc"))
    }

    @Test
    fun refusesToEncodeBadIds() {
        assertThrows(IllegalArgumentException::class.java) { QrPayload.encode("a:b") }
        assertThrows(IllegalArgumentException::class.java) { QrPayload.encode("") }
    }
}
