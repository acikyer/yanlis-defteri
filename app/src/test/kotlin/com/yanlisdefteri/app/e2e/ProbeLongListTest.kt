package com.yanlisdefteri.app.e2e

import androidx.compose.runtime.Composable
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.yanlisdefteri.app.testing.ui.DeadButtonProbe
import com.yanlisdefteri.app.testing.ui.reactionWindow
import com.yanlisdefteri.app.testing.ui.setResettableContent
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Uzun listenin sonundaki ölü düğme; onlarca basış sürdüğü için yalnız JVM'de koşar. */
@RunWith(AndroidJUnit4::class)
class ProbeLongListTest {
    @get:Rule
    val compose = createComposeRule()

    private fun assertOnlyLastIsDead(content: @Composable () -> Unit) {
        val reset = compose.setResettableContent(content)
        val probe = DeadButtonProbe(compose, reset, waitMillis = reactionWindow())

        val message = assertThrows(AssertionError::class.java) { probe.probe() }.message.orEmpty()

        assertTrue(message, message.startsWith("1 sessiz düğme") && message.contains("'Sonuncu'"))
    }

    @Test
    fun deadButtonAtTheEndOfLazyListIsFound() = assertOnlyLastIsDead { LongList("Sonuncu") }

    @Test
    fun deadButtonInsideANestedRowIsFound() = assertOnlyLastIsDead { NestedRowBelowFold("Sonuncu") }
}
