package com.yanlisdefteri.app.e2e

import androidx.compose.runtime.Composable
import androidx.test.platform.app.InstrumentationRegistry
import androidx.compose.ui.unit.dp
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.Modifier
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.clickable
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.yanlisdefteri.app.testing.ui.AuditResult
import com.yanlisdefteri.app.testing.ui.ScreenAuditor
import androidx.compose.material3.R as MaterialR
import com.yanlisdefteri.app.ui.components.AppTextField
import com.yanlisdefteri.app.ui.components.BottomNavBar
import com.yanlisdefteri.app.ui.components.BottomNavItem
import com.yanlisdefteri.app.ui.components.Chip
import com.yanlisdefteri.app.ui.components.Stepper
import com.yanlisdefteri.app.ui.icons.AppIcons
import com.yanlisdefteri.app.ui.theme.YanlisDefteriTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ScreenAuditorTest {
    @get:Rule
    val compose = createComposeRule()

    private fun auditSample(content: @Composable () -> Unit): AuditResult {
        compose.setContent { content() }
        return ScreenAuditor(compose, listOf("Örnek"), emptyList(), sampleValues, catalog = sampleCatalog).audit()
    }

    private fun failureOf(content: @Composable () -> Unit): String =
        assertThrows(AssertionError::class.java) { auditSample(content) }.message.orEmpty()

    @Test
    fun listedElementsPassAndUnseenRowsAreReturned() {
        val result = auditSample { GoodScreen() }

        assertEquals(listOf("Say", "Aç", "Gönder", "Bildirim", "Gölge ayarı", "Pasif"), result.matched.map { it.label })
        assertEquals(listOf("{n}. satır", "{ders}"), result.unseen.map { it.label })
    }

    @Test
    fun everyKindOfFaultIsReportedTogether() {
        val message = failureOf { FaultyScreen() }

        assertTrue(message, message.contains("Listede yok: 'Sil'"))
        assertEquals(message, 2, message.lines().count { it.startsWith("- Etiketsiz öğe") })
        assertTrue(message, message.contains("48dp altında: 'Say'"))
        assertTrue(message, message.contains("boyutu sıfır: 'Aç'"))
        assertTrue(message, message.contains("boyutu sıfır: 'Gönder'"))
    }

    @Test
    fun unlistedRowAtTheEndOfLazyListIsFound() {
        val message = failureOf { LongList("Gizli") }

        assertTrue(message, message.contains("Listede yok: 'Gizli'"))
        assertEquals(message, 1, message.lines().count { it.startsWith("- ") })
    }

    @Test
    fun designSystemControlsPassWithTheRealCatalog() {
        compose.setContent {
            YanlisDefteriTheme {
                BottomNavBar(
                    items =
                        listOf("Ana ekran", "Defter", "Konular", "A4").map { BottomNavItem(it, it, AppIcons.Book) },
                    selected = "Defter",
                    onSelect = {},
                    onAdd = {},
                )
            }
        }

        val result = ScreenAuditor(compose, listOf("Ortak alt menü"), emptyList()).audit()

        assertEquals(listOf("GEZ-01", "GEZ-02", "GEZ-03", "GEZ-04", "GEZ-05"), result.matched.map { it.code }.sorted())
    }

    @Test
    fun textFieldIsNamedByItsLabelAndSmallChipStillHasFullTarget() {
        compose.setContent {
            YanlisDefteriTheme {
                Column {
                    AppTextField(value = "gizli-deger", onValueChange = {}, label = "Model")
                    Chip(text = "Deneme", selected = false, onClick = {})
                    Stepper(value = 3, onValueChange = {}, range = 1..5)
                }
            }
        }
        val rows =
            listOf("Model", "Deneme", "Azalt", "Artır").map {
                com.yanlisdefteri.app.testing.catalog
                    .CatalogRow("Örnek", it, it, "x")
            }

        val result = ScreenAuditor(compose, listOf("Örnek"), emptyList(), catalog = rows).audit()

        assertEquals(emptyList<String>(), result.unseen.map { it.label })
    }

    @Test
    fun systemControlIsMeasuredByItsTouchBoundsAndOwnControlIsNot() {
        val handle =
            InstrumentationRegistry
                .getInstrumentation()
                .targetContext
                .getString(MaterialR.string.m3c_bottom_sheet_drag_handle_description)

        val message =
            failureOf {
                Column {
                    listOf(handle, "Say").forEach { name ->
                        Box(Modifier.size(32.dp, 48.dp).semantics { contentDescription = name }.clickable {})
                    }
                }
            }

        assertEquals(message, 1, message.lines().count { it.startsWith("- ") })
        assertTrue(message, message.contains("48dp altında: 'Say'"))
    }

    @Test
    fun unknownSectionNameIsRejected() {
        compose.setContent { }

        assertThrows(IllegalArgumentException::class.java) { ScreenAuditor(compose, listOf("Ana ekrn"), emptyList()).audit() }
    }
}
