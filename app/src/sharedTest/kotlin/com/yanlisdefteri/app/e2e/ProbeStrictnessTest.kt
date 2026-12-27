package com.yanlisdefteri.app.e2e

import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.yanlisdefteri.app.testing.ui.DeadButtonProbe
import com.yanlisdefteri.app.testing.ui.setResettableContent
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Aracın yanlışlıkla geçirmemesi gereken ekranlar. */
@RunWith(AndroidJUnit4::class)
class ProbeStrictnessTest {
    @get:Rule
    val compose = createComposeRule()

    private fun failureOf(probe: DeadButtonProbe): String =
        assertThrows(AssertionError::class.java) { probe.probe() }.message.orEmpty()

    @Test
    fun countdownDoesNotCountAsAReaction() {
        val reset = compose.setResettableContent { Countdown() }

        val message = failureOf(DeadButtonProbe(compose, reset))

        assertTrue(message, message.contains("'1. satır' (1.): basınca hiçbir şey değişmedi"))
    }

    @Test
    fun workingButtonNextToACountdownPasses() {
        val reset = compose.setResettableContent { Countdown(working = true) }

        assertEquals(listOf("1. satır"), DeadButtonProbe(compose, reset).probe())
    }

    @Test
    fun lateDataIsReportedAsAnUnstableScreen() {
        val reset = compose.setResettableContent { LateData() }

        val message = failureOf(DeadButtonProbe(compose, reset))

        assertTrue(message, message.contains("ekran durağan değil"))
    }

    @Test
    fun emptyOrLoadingScreenFailsUnlessAllowed() {
        val reset = compose.setResettableContent { LoadingScreen() }

        val message = failureOf(DeadButtonProbe(compose, reset))

        assertTrue(message, message.startsWith("Basılacak düğme yok"))
        assertEquals(emptyList<String>(), DeadButtonProbe(compose, reset, allowEmpty = true).probe())
    }

    @Test
    fun unboundPlaceholderInAllowedIsRejected() {
        val allowed = mapOf("{ders}" to "örnek neden")

        assertThrows(IllegalArgumentException::class.java) { DeadButtonProbe(compose, {}, allowed) }
        val reset = compose.setResettableContent { DeadScreen() }
        val bound = DeadButtonProbe(compose, reset, mapOf("{ad}" to "örnek neden"), mapOf("ad" to setOf("Say", "Aç")))
        assertEquals(emptyList<String>(), bound.probe())
    }

    @Test
    fun allowedEntryThatMatchesNothingFails() {
        val reset = compose.setResettableContent { DeadScreen() }
        val allowed = mapOf("Say" to "örnek neden", "Aç" to "örnek neden", "Sil" to "örnek neden")

        val message = failureOf(DeadButtonProbe(compose, reset, allowed))

        assertTrue(message, message.contains("Hiçbir düğmeye uymayan izin kalıbı: [Sil]"))
    }
}
