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
    fun changingAToolOnOriginalStartsFromUntouchedSettings() {
        val original = EditSettings(useOriginal = true)

        assertEquals(EditSettings(sharpness = 20), original.withValue(EditTool.SHARPNESS, 20f))
        assertEquals(EditSettings(quarterTurns = 1), original.rotated())
    }

    @Test
    fun valuesAreLimited() {
        val settings = EditSettings(quarterTurns = 3)

        assertEquals(0, settings.rotated().quarterTurns)
        assertEquals(MAX_TILT, settings.withValue(EditTool.ROTATE, 40f).tiltDegrees)
        assertEquals(MAX_STRENGTH, settings.withValue(EditTool.PEN, 140f).penRemoval)
    }

    @Test
    fun penTapKeepsChosenStrength() {
        val settings = EditSettings(penRemoval = 20)

        assertEquals(settings, settings.onToolTapped(EditTool.PEN, alreadySelected = false))
        assertEquals(EditSettings(), EditSettings().onToolTapped(EditTool.PEN, alreadySelected = true))
    }
}
