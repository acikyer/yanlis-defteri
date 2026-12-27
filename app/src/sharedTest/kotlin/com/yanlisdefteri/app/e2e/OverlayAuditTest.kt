package com.yanlisdefteri.app.e2e

import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.window.Dialog
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.yanlisdefteri.app.testing.ui.ScreenAuditor
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Ayrı pencerede açılan düğmeler de denetime girer. */
@RunWith(AndroidJUnit4::class)
open class OverlayAuditTest {
    @get:Rule
    val compose = createComposeRule()

    private fun assertHiddenIsSeen(content: @Composable () -> Unit) {
        compose.setContent { content() }
        val auditor = ScreenAuditor(compose, listOf("Örnek"), emptyList(), sampleValues, catalog = sampleCatalog)

        val message = assertThrows(AssertionError::class.java) { auditor.audit() }.message.orEmpty()

        assertTrue(message, message.contains("Listede yok: 'Gizli'"))
    }

    @Test
    fun buttonsInsideADialogAreSeen() =
        assertHiddenIsSeen {
            Dialog(onDismissRequest = {}) { Button({}) { Text("Gizli") } }
        }

    @Test
    fun buttonsInsideADropdownMenuAreSeen() =
        assertHiddenIsSeen {
            DropdownMenu(expanded = true, onDismissRequest = {}) { DropdownMenuItem(text = { Text("Gizli") }, onClick = {}) }
        }

    @OptIn(ExperimentalMaterial3Api::class)
    @Test
    fun buttonsInsideABottomSheetAreSeen() =
        assertHiddenIsSeen {
            ModalBottomSheet(onDismissRequest = {}, dragHandle = null) { Button({}) { Text("Gizli") } }
        }
}
