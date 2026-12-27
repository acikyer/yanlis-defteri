package com.yanlisdefteri.app.e2e

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.yanlisdefteri.app.testing.system.onRobolectric
import com.yanlisdefteri.app.testing.ui.DeadButtonProbe
import com.yanlisdefteri.app.testing.ui.reactionWindow
import com.yanlisdefteri.app.testing.ui.setResettableContent
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Tembel listelerin düğümleri yeniden kurmasında ve geç göstermesinde aracın yanılmaması. */
@RunWith(AndroidJUnit4::class)
class ProbeRecyclingTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun recreatedNodesAreNotCountedAsNewButtons() {
        // Telefonda her basış saniyeler sürer; 6 satır da kaydırıp yeniden kurdurmaya yeter.
        val rows = if (onRobolectric) 10 else 6
        val reset = compose.setResettableContent { RecreatedRows(rows) }

        val pressed = DeadButtonProbe(compose, reset, waitMillis = reactionWindow()).probe()

        assertEquals((1..rows).map { "$it. satır" }, pressed)
    }

    @Test
    fun briefOffScreenOpeningIsRetried() {
        var openings = 0
        // Üçüncü kurulum ilk basış denemesinin açılışıdır.
        val reset = compose.setResettableContent { BrieflyHiddenButton { ++openings == 3 } }

        assertEquals(listOf("Aç"), DeadButtonProbe(compose, reset, waitMillis = reactionWindow()).probe())
    }

    @Test
    fun buttonLostWhileFingerprintingIsRetried() {
        var openings = 0
        // Dördüncü kurulum, basıştan sonraki dokunmadan karşılaştırma açılışıdır.
        val reset =
            compose.setResettableContent {
                val lost = remember { ++openings == 4 }
                var shown by remember { mutableStateOf(true) }
                var pressed by remember { mutableStateOf(false) }
                val name =
                    OnPrinted("Aç") {
                        if (lost && shown) {
                            compose.runOnUiThread { shown = false }
                            compose.waitForIdle()
                        }
                    }
                if (shown) {
                    Box(
                        Modifier
                            .size(48.dp)
                            .semantics { set(SemanticsProperties.ContentDescription, name) }
                            .clickable { pressed = true },
                    )
                }
                if (pressed) Text("Açıldı")
            }

        assertEquals(listOf("Aç"), DeadButtonProbe(compose, reset, waitMillis = reactionWindow()).probe())
        assertEquals("Kaybolan düğmeden sonra ekran bir kez daha açılmalı", 5, openings)
    }

    /** Parmak izi metne çevrilirken [onPrinted] çalışır; düğme tam o sırada kaybolabilsin. */
    private class OnPrinted(
        private val name: String,
        private val onPrinted: () -> Unit,
    ) : AbstractList<String>() {
        override val size = 1

        override fun get(index: Int) = name

        override fun toString(): String {
            onPrinted()
            return "[$name]"
        }
    }

    @Test
    fun sameNamedButtonsFarApartAreBothPressed() {
        val reset = compose.setResettableContent { FarApartSameNames() }
        val probe = DeadButtonProbe(compose, reset, waitMillis = reactionWindow())

        val message = assertThrows(AssertionError::class.java) { probe.probe() }.message.orEmpty()

        assertTrue(message, message.startsWith("1 sessiz düğme") && message.contains("'Sil' (2.)"))
    }
}
