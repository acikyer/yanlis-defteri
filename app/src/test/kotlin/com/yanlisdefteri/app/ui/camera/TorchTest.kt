package com.yanlisdefteri.app.ui.camera

import androidx.camera.core.CameraState
import org.junit.Assert.assertEquals
import org.junit.Test

class TorchTest {
    @Test
    fun torchIsAppliedEveryTimeTheCameraOpens() {
        val applied = mutableListOf<Boolean>()
        val states =
            listOf(
                CameraState.Type.OPENING,
                CameraState.Type.OPEN,
                CameraState.Type.CLOSING,
                CameraState.Type.CLOSED,
                CameraState.Type.OPEN,
            )

        states.forEach { applyTorchOnOpen(it, wanted = true) { on -> applied += on } }

        assertEquals(listOf(true, true), applied)
    }
}
