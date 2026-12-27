package com.yanlisdefteri.app.e2e

import androidx.compose.runtime.Composable
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.yanlisdefteri.app.testing.ui.DeadButtonProbe
import com.yanlisdefteri.app.testing.ui.reactionWindow
import com.yanlisdefteri.app.testing.ui.setResettableContent
<<<<<<< HEAD
import org.junit.Assert.assertEquals
=======
>>>>>>> origin/main
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class WalkGapProbeTest {
    @get:Rule
    val compose = createComposeRule()

    private fun failureOf(content: @Composable () -> Unit): String {
        val reset = compose.setResettableContent { content() }
        val probe = DeadButtonProbe(compose, reset, waitMillis = reactionWindow())
        return assertThrows(AssertionError::class.java) { probe.probe() }.message.orEmpty()
    }

    @Test
    fun deadTrailingIconOfATextFieldIsReported() {
        val message = failureOf { DeadTrailingIcon() }

        assertTrue(message, message.startsWith("1 sessiz düğme") && message.contains("'Sil, x'"))
    }

    @Test
    fun buttonWithoutAPlaceFailsTheProbe() {
        val message = failureOf { ButtonInUnwalkableContainer() }

        assertTrue(message, message.startsWith("Yeri bulunamayan") && message.contains("Aç"))
    }

    @Test
    fun pinnedClickableHeaderDoesNotMergeSameNamedRows() {
        val message = failureOf { PinnedHeaderRows() }

        assertTrue(message, message.startsWith("1 sessiz düğme") && message.contains("'Say'"))
    }
<<<<<<< HEAD

    @Test
    fun buttonsOfARowOpenedInTheMiddleAreNotReportedWithoutAPlace() {
        val reset = compose.setResettableContent { RowStartingInTheMiddle() }

        val pressed = DeadButtonProbe(compose, reset, waitMillis = reactionWindow()).probe()

        assertEquals((1..20).map { "$it. satır" }.toSet(), pressed.toSet())
    }
=======
>>>>>>> origin/main
}
