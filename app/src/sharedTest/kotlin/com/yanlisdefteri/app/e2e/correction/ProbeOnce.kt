package com.yanlisdefteri.app.e2e.correction

import androidx.compose.ui.test.junit4.ComposeTestRule
import com.yanlisdefteri.app.testing.ui.DeadButtonProbe
import org.junit.Assert.assertEquals

private const val ELSEWHERE = "Başka bir durumda basılır ya da bu durumda basmak bir şey değiştirmez"

// Süre bu ekranlardaki en uzun sanal gecikmeden (300 ms önizleme) uzundur; sahte kapılar hemen yanıtlar.
private const val PROBE_WAIT_MS = 500L

// Her düğme tek durumda basılır; [pressed] tam eşleşmesi yeni eklenen düğmenin denetimsiz geçmesini önler.
internal fun ComposeTestRule.probeOnce(
    open: () -> Unit,
    skipped: List<String>,
    pressed: List<String>,
) {
    val probe = DeadButtonProbe(this, open, skipped.associateWith { ELSEWHERE }, waitMillis = PROBE_WAIT_MS)
    assertEquals(pressed, probe.probe())
}
