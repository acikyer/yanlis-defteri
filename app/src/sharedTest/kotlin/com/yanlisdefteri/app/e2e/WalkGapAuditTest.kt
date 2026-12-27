package com.yanlisdefteri.app.e2e

import androidx.compose.runtime.Composable
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.yanlisdefteri.app.testing.ui.ScreenAuditor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class WalkGapAuditTest {
    @get:Rule
    val compose = createComposeRule()

    private fun audit(content: @Composable () -> Unit) {
        compose.setContent { content() }
        ScreenAuditor(compose, listOf("Örnek"), emptyList(), sampleValues, catalog = sampleCatalog).audit()
    }

    private fun assertOneHiddenButton(content: @Composable () -> Unit) {
        val message = assertThrows(AssertionError::class.java) { audit(content) }.message.orEmpty()

        val problems = message.lines().filter { it.startsWith("- ") }
        assertEquals(message, 1, problems.count { it.startsWith("- Ekran dışında ya da boyutu sıfır: 'Aç'") })
        assertEquals(message, 1, problems.size)
    }

    @Test
    fun rowRebuiltDuringTheWalkIsNotReportedOffScreen() = audit { RowRebuiltWhileWalking() }

    @Test
    fun hiddenButtonSharingItsNameWithAVisibleOneIsReported() = assertOneHiddenButton { HiddenNamesake() }

    @Test
    fun hiddenNamesakeInASilentListSurvivesTheSecondPass() = assertOneHiddenButton { HiddenNamesakeInSilentList() }
}
