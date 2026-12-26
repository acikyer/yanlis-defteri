package com.yanlisdefteri.app.ui.scan

import com.yanlisdefteri.app.scan.DetectedCode
import com.yanlisdefteri.app.scan.FramePoint
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate

class CameraStatusTest {
    @Test
    fun requestResultDecidesWhetherSettingsAreNeeded() {
        assertEquals(CameraStatus.READY, statusAfterRequest(granted = true, canAskAgain = false))
        assertEquals(CameraStatus.DENIED, statusAfterRequest(granted = false, canAskAgain = true))
        assertEquals(CameraStatus.BLOCKED, statusAfterRequest(granted = false, canAskAgain = false))
    }

    @Test
    fun resumeRereadsPermission() {
        assertEquals(CameraStatus.READY, statusOnResume(CameraStatus.BLOCKED, granted = true))
        assertEquals(CameraStatus.DENIED, statusOnResume(CameraStatus.READY, granted = false))
        assertEquals(CameraStatus.BLOCKED, statusOnResume(CameraStatus.BLOCKED, granted = false))
        assertEquals(CameraStatus.REQUESTING, statusOnResume(CameraStatus.REQUESTING, granted = false))
    }

    @Test
    fun frontCameraCornersAreMirrored() {
        val code = DetectedCode("a", listOf(FramePoint(0.25f, 0.5f)))

        assertEquals(listOf(FramePoint(0.75f, 0.5f)), code.mirrored().corners)
    }

    @Test
    fun sourceLineUsesTurkishMonthAndSkipsEmptySource() {
        val day = LocalDate.of(2026, 12, 25)

        assertEquals("Matematik soru bankası, 25 Aralık", sourceLine("Matematik soru bankası", day))
        assertEquals("25 Aralık", sourceLine("", day))
    }
}
