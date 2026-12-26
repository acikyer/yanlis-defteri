package com.yanlisdefteri.app.e2e

import android.app.Activity
import android.app.Instrumentation
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.test.espresso.intent.Intents.intending
import androidx.test.espresso.intent.matcher.IntentMatchers.anyIntent
import androidx.test.espresso.intent.rule.IntentsRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.yanlisdefteri.app.testing.ui.DeadButtonProbe
import com.yanlisdefteri.app.testing.ui.setResettableContent
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class DeadButtonProbeTest {
    @get:Rule(order = 0)
    val intents = IntentsRule()

    @get:Rule(order = 1)
    val compose = createComposeRule()

    @Test
    fun workingButtonsPassAndDisabledIsNotPressed() {
        val reset = compose.setResettableContent { GoodScreen() }
        // Telefonda paylaşma penceresi gerçekten açılmasın.
        intending(anyIntent()).respondWith(Instrumentation.ActivityResult(Activity.RESULT_CANCELED, null))

        val pressed = DeadButtonProbe(compose, reset).probe()

        assertEquals(listOf("Say", "Aç", "Gönder", "Bildirim", "Gölge ayarı"), pressed)
    }

    @Test
    fun allDeadButtonsAreReportedTogether() {
        val reset = compose.setResettableContent { DeadScreen() }

        val message = assertThrows(AssertionError::class.java) { DeadButtonProbe(compose, reset).probe() }.message.orEmpty()

        assertTrue(message, message.startsWith("2 sessiz düğme"))
        assertTrue(message, message.contains("'Say'") && message.contains("'Aç'"))
    }

    @Test
    fun allowedSilentButtonIsSkippedOnlyWithReason() {
        val reset = compose.setResettableContent { DeadScreen() }
        val allowed = mapOf("Say" to "örnek neden", "Aç" to "örnek neden")

        assertEquals(emptyList<String>(), DeadButtonProbe(compose, reset, allowed).probe())
        assertThrows(IllegalArgumentException::class.java) { DeadButtonProbe(compose, reset, mapOf("Say" to " ")) }
    }

    @Test
    fun deadButtonAtTheEndOfLazyListIsFound() {
        val reset = compose.setResettableContent { LongList("Sonuncu") }

        val probe = DeadButtonProbe(compose, reset, waitMillis = 100)

        val message = assertThrows(AssertionError::class.java) { probe.probe() }.message.orEmpty()

        assertTrue(message, message.startsWith("1 sessiz düğme"))
        assertTrue(message, message.contains("'Sonuncu'"))
    }
}
