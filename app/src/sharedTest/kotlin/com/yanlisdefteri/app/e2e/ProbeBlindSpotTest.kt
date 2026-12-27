package com.yanlisdefteri.app.e2e

import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.yanlisdefteri.app.testing.ui.DeadButtonProbe
import com.yanlisdefteri.app.testing.ui.ScreenAuditor
import com.yanlisdefteri.app.testing.ui.setResettableContent
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Aracın daha önce gözden kaçırdığı ya da yanlış bildirdiği ekranlar. */
@RunWith(AndroidJUnit4::class)
class ProbeBlindSpotTest {
    @get:Rule
    val compose = createComposeRule()

    private fun failureOf(probe: DeadButtonProbe): String =
        assertThrows(AssertionError::class.java) { probe.probe() }.message.orEmpty()

    @Test
    fun slowBackgroundChangeDoesNotCountAsAReaction() {
        val reset = compose.setResettableContent { LateChange() }

        val message = failureOf(DeadButtonProbe(compose, reset))

        assertTrue(message, message.startsWith("1 sessiz düğme") && message.contains("'1. satır'"))
    }

    @Test
    fun workingButtonWithASlowBackgroundChangePasses() {
        val reset = compose.setResettableContent { LateChange(working = true) }

        assertEquals(listOf("1. satır"), DeadButtonProbe(compose, reset).probe())
    }

    @Test
    fun deadCardIsNotSavedByAButtonInItsMiddle() {
        val reset = compose.setResettableContent { DeadCard(overlaid = false) }

        val message = failureOf(DeadButtonProbe(compose, reset))

        assertTrue(message, message.startsWith("1 sessiz düğme") && message.contains("'Aç'"))
    }

    @Test
    fun deadCardIsNotSavedByAButtonDrawnOverIt() {
        val reset = compose.setResettableContent { DeadCard(overlaid = true) }

        val message = failureOf(DeadButtonProbe(compose, reset))

        assertTrue(message, message.startsWith("1 sessiz düğme") && message.contains("'Aç'"))
    }

    @Test
    fun fullyCoveredButtonIsReported() {
        val reset = compose.setResettableContent { CoveredButton() }

        val probe = DeadButtonProbe(compose, reset)

        val message = runCatching { probe.probe() }.exceptionOrNull()?.message.orEmpty()

        val diagnosis = (listOf(message) + probe.pressLog).joinToString("\n")
        assertTrue(diagnosis, message.contains("'Aç' (1.): üstü kapalı"))
    }

    @Test
    fun deadSliderIsReported() {
        val reset = compose.setResettableContent { Sliders() }

        val message = failureOf(DeadButtonProbe(compose, reset))

        assertTrue(message, message.startsWith("1 sessiz düğme") && message.contains("'Ölü sürgü'"))
    }

    @Test
    fun verticalListInsideAScrollingPageIsNotReportedOffScreen() {
        compose.setContent { ListInScrollingPage() }

        ScreenAuditor(compose, listOf("Örnek"), emptyList(), sampleValues, catalog = sampleCatalog).audit()
    }
}
