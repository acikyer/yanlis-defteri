package com.yanlisdefteri.app.testing.ui

import org.junit.Assert.assertEquals
import org.junit.Test

private class Item(
    override val isOversized: Boolean,
    override val shown: Boolean,
) : Swept {
    override val labels = listOf("Say")
}

class UnreachedOversizedTest {
    @Test
    fun normalSizedNamesakeDoesNotMaskAnOversizedItemTheSweepMissed() {
        val large = Item(isOversized = true, shown = false)

        assertEquals(listOf(large), unreachedOversized(listOf(large), listOf(Item(isOversized = false, shown = true))))
    }

    @Test
    fun oversizedItemReachedByTheSweepIsDropped() {
        val large = Item(isOversized = true, shown = false)

        assertEquals(emptyList<Item>(), unreachedOversized(listOf(large), listOf(Item(isOversized = true, shown = true))))
    }

    @Test
    fun unshownOversizedNamesakeInTheSweepIsReported() {
        val missed = Item(isOversized = true, shown = false)
        val swept = listOf(Item(isOversized = true, shown = true), missed)

        assertEquals(listOf(missed), unreachedOversized(listOf(Item(isOversized = true, shown = false)), swept))
    }
}
