package com.yanlisdefteri.app.e2e.correction

import androidx.compose.ui.test.junit4.ComposeTestRule
import com.yanlisdefteri.app.testing.ui.DeadButtonProbe
import org.junit.Assert.assertEquals

// Süre bu ekranlardaki en uzun sanal gecikmeden (300 ms önizleme) uzundur; sahte kapılar hemen yanıtlar.
private const val PROBE_WAIT_MS = 500L

/** Bir düğmeye bu durumda neden basılmadığı. */
internal enum class Skip(
    val reason: String,
) {
    BEHIND_DIALOG("Açık pencerenin ya da tam ekran görselin arkasında kalır"),
    SELECTED("Zaten seçili ya da odakta; yeniden basmak bir şey değiştirmez"),
    OTHER_STATE("Aynı düğme bu ekranın başka bir durumunda basılır"),
}

internal fun otherState(names: List<String>) = mapOf(Skip.OTHER_STATE to names)

/** Basılan düğmelerin sıralı adları; sıra yerleşime göre değiştiği için sıralanır. */
internal fun ComposeTestRule.pressOnce(
    open: () -> Unit,
    skipped: Map<Skip, List<String>>,
): List<String> {
    val allowed = skipped.flatMap { (why, names) -> names.map { it to why.reason } }.toMap()
    return DeadButtonProbe(this, open, allowed, waitMillis = PROBE_WAIT_MS).probe().sorted()
}

// Her düğme tek durumda basılır; [pressed] birebir eşleşmesi yeni eklenen düğmenin denetimsiz geçmesini önler.
internal fun ComposeTestRule.probeOnce(
    open: () -> Unit,
    skipped: Map<Skip, List<String>>,
    pressed: List<String>,
) = assertEquals(pressed.sorted(), pressOnce(open, skipped))
