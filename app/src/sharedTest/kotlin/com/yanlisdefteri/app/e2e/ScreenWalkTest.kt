package com.yanlisdefteri.app.e2e

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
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

@RunWith(AndroidJUnit4::class)
class ScreenWalkTest {
    @get:Rule
    val compose = createComposeRule()

    private fun audit(content: @Composable () -> Unit) {
        compose.setContent { content() }
        ScreenAuditor(compose, listOf("Örnek"), emptyList(), sampleValues, catalog = sampleCatalog).audit()
    }

    private fun assertOnlyHiddenIsReported(content: @Composable () -> Unit) {
        val message = assertThrows(AssertionError::class.java) { audit(content) }.message.orEmpty()

        val problems = message.lines().filter { it.startsWith("- ") }
        assertTrue(message, problems.isNotEmpty() && problems.all { it.startsWith("- Listede yok: 'Gizli'") })
    }

    @Test
    fun nestedRowBelowTheFoldIsWalked() = assertOnlyHiddenIsReported { NestedRowBelowFold("Gizli") }

    @Test
    fun listOnALaterPagerPageIsWalked() = assertOnlyHiddenIsReported { ListOnLaterPage("Gizli") }

    @Test
    fun deadButtonInsideANestedRowIsFound() {
        val reset = compose.setResettableContent { NestedRowBelowFold("Sonuncu") }

        val probe = DeadButtonProbe(compose, reset, waitMillis = 100)

        val message = assertThrows(AssertionError::class.java) { probe.probe() }.message.orEmpty()

        assertTrue(message, message.startsWith("1 sessiz düğme") && message.contains("'Sonuncu'"))
    }

    @Test
    fun cardsTallerThanAStepAreNotReportedOffScreen() = audit { TallCards() }

    @Test
    fun partlyVisibleChipsAreNotReportedOffScreen() =
        audit {
            Row(Modifier.horizontalScroll(rememberScrollState())) {
                repeat(20) { Button({}) { Text("${it + 1}. satır") } }
            }
        }

    @Test
    fun oneTextFragmentDoesNotListAWholeRow() {
        compose.setContent { TwoLineRow() }
        val auditor = ScreenAuditor(compose, listOf("Örnek"), emptyList(), sampleValues, catalog = sampleCatalog)

        val message = assertThrows(AssertionError::class.java) { auditor.audit() }.message.orEmpty()

        assertTrue(message, message.contains("Listede yok: 'Say, alt yazı'"))
    }

    @Test
    fun fragmentMatchingIsOptInPerCode() {
        compose.setContent { TwoLineRow() }
        val auditor =
            ScreenAuditor(
                compose,
                listOf("Örnek"),
                listOf("ORN-0"),
                sampleValues,
                fragmentCodes = setOf("ORN-0"),
                catalog = sampleCatalog,
            )

        assertEquals(listOf("ORN-0"), auditor.audit().matched.map { it.code })
    }

    @Test
    fun emptyOrLoadingScreenFailsTheAudit() {
        compose.setContent { LoadingScreen() }
        val auditor = ScreenAuditor(compose, listOf("Örnek"), listOf("ORN-0"), sampleValues, catalog = sampleCatalog)

        val message = assertThrows(AssertionError::class.java) { auditor.audit() }.message.orEmpty()

        assertTrue(message, message.contains("Beklenen görülmedi: ORN-0 'Say'"))
    }
}
