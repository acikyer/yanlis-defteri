package com.yanlisdefteri.app.ui.edit

import org.junit.Assert.assertEquals
import org.junit.Test

class EditRulesTest {
    @Test
    fun printQualityBoundaries() {
        assertEquals(PrintQuality.READY, printQuality(300))
        assertEquals(PrintQuality.SOFT, printQuality(299))
        assertEquals(PrintQuality.SOFT, printQuality(200))
        assertEquals(PrintQuality.POOR, printQuality(199))
    }

    @Test
    fun changingAToolOnOriginalStartsFromStandardSettingsAndKeepsDirection() {
        val original = EditSettings(useOriginal = true, quarterTurns = 1)
        val standard = EditSettings(quarterTurns = 1, shadow = 70, sharpness = 50, erasePen = true)

        assertEquals(standard.copy(sharpness = 20), original.withValue(EditTool.SHARPNESS, 20f))
        assertEquals(standard.copy(quarterTurns = 2), original.rotated())
        assertEquals(standard, original.onToolTapped(EditTool.PEN, alreadySelected = false))
    }

    @Test
    fun valuesAreLimited() {
        val settings = EditSettings(quarterTurns = 3)

        assertEquals(0, settings.rotated().quarterTurns)
        assertEquals(MAX_TILT, settings.withValue(EditTool.ROTATE, 40f).tiltDegrees)
        assertEquals(MAX_STRENGTH, settings.withValue(EditTool.SHADOW, 140f).shadow)
    }

    @Test
    fun penTapTurnsRemovalOnOnlyOnFirstTap() {
        val off = EditSettings()

        assertEquals(off.copy(erasePen = true), off.onToolTapped(EditTool.PEN, alreadySelected = false))
        assertEquals(off, off.onToolTapped(EditTool.PEN, alreadySelected = true))
    }
}
