package com.yanlisdefteri.app.e2e

import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.yanlisdefteri.app.testing.ui.DeadButtonProbe
import com.yanlisdefteri.app.testing.ui.setResettableContent
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Geç gelen tepki, önbelleğe alınan veri ve alt sayfa: zamana ve basılan noktaya bağlı durumlar. */
@RunWith(AndroidJUnit4::class)
class ProbeTimingTest {
    @get:Rule
    val compose = createComposeRule()

    private fun failureOf(probe: DeadButtonProbe): String =
        assertThrows(AssertionError::class.java) { probe.probe() }.message.orEmpty()

    @Test
    fun reactionAfterABackgroundChangeIsSeen() {
        val reset = compose.setResettableContent { DelayedReaction() }

        assertEquals(listOf("1. satır"), DeadButtonProbe(compose, reset).probe())
    }

    @Test
    fun dataCachedAfterTheFirstOpenDoesNotHideADeadButton() {
        val cache = mutableStateOf(false)
        val reset = compose.setResettableContent { CachedData(cache) }

        val message = failureOf(DeadButtonProbe(compose, reset))

        assertTrue(message, message.contains("'1. satır' (1.): ekran durağan değil"))
    }

    @Test
    fun buttonThatOnlyAnswersTheScreenReaderIsReported() {
        val reset = compose.setResettableContent { SemanticsOnlyButton() }

        val message = failureOf(DeadButtonProbe(compose, reset))

        assertTrue(message, message.contains("'Aç' (1.): basınca hiçbir şey değişmedi"))
    }

    @Test
    fun tallBottomSheetHasNoDeadButtons() = assertSheetPasses(500.dp)

    @Test
    fun shortBottomSheetHasNoDeadButtons() = assertSheetPasses(100.dp)

    private fun assertSheetPasses(height: Dp) {
        val reset = compose.setResettableContent { BottomSheet(height) }

        assertEquals(listOf("Close sheet", "Drag handle", "Say"), DeadButtonProbe(compose, reset).probe().sorted())
    }
}
