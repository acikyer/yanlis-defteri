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

/** Tembel listelerin düğümleri yeniden kurmasında ve geç göstermesinde aracın yanılmaması. */
@RunWith(AndroidJUnit4::class)
class ProbeRecyclingTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun recreatedNodesAreNotCountedAsNewButtons() {
        val reset = compose.setResettableContent { RecreatedRows() }

        val pressed = DeadButtonProbe(compose, reset, waitMillis = 100).probe()

        assertEquals((1..10).map { "$it. satır" }, pressed)
    }

    @Test
    fun briefOffScreenOpeningIsRetried() {
        var openings = 0
        // Üçüncü kurulum ilk basış denemesinin açılışıdır.
        val reset = compose.setResettableContent { BrieflyHiddenButton { ++openings == 3 } }

        assertEquals(listOf("Aç"), DeadButtonProbe(compose, reset, waitMillis = 100).probe())
    }

    @Test
    fun sameNamedButtonsFarApartAreBothPressed() {
        val reset = compose.setResettableContent { FarApartSameNames() }
        val probe = DeadButtonProbe(compose, reset, waitMillis = 100)

        val message = assertThrows(AssertionError::class.java) { probe.probe() }.message.orEmpty()

        assertTrue(message, message.startsWith("1 sessiz düğme") && message.contains("'Sil' (2.)"))
    }
}
