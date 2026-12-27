package com.yanlisdefteri.app.ui.pdf

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.height
import androidx.compose.ui.unit.width
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.yanlisdefteri.app.testing.captureScreen
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

private const val A4_RATIO = 0.707f

@RunWith(AndroidJUnit4::class)
@Config(qualifiers = "w960dp-h960dp-xhdpi")
class PdfLandscapeCellTest {
    @get:Rule
    val compose = createComposeRule()

    private var size by mutableStateOf(DpSize(360.dp, 640.dp))

    private fun show(fontScale: Float = 1f) {
        compose.captureScreen("pdf-land-$fontScale") {
            val density = LocalDensity.current.density
            CompositionLocalProvider(LocalDensity provides Density(density, fontScale)) {
                Box(Modifier.requiredSize(size.width, size.height)) {
                    PdfPagesContent(
                        state = PdfPagesUiState(loading = false, name = "deneme.pdf", pageCount = 12, selected = setOf(0)),
                        loadPreview = { _, _ -> null },
                        onBack = {},
                        onPickAnother = {},
                        onToggle = {},
                        onSubmit = {},
                    )
                }
            }
        }
    }

    private fun resize(
        width: Int,
        height: Int,
    ) {
        size = DpSize(width.dp, height.dp)
        compose.waitForIdle()
    }

    private fun cell() = compose.onNodeWithContentDescription("Sayfa 1").getUnclippedBoundsInRoot()

    private fun SemanticsNodeInteraction.layout(): TextLayoutResult {
        val results = mutableListOf<TextLayoutResult>()
        performSemanticsAction(SemanticsActions.GetTextLayoutResult) { it(results) }
        return results.single()
    }

    @Test
    fun landscapeCellIsNotSmallerThanPortraitCell() {
        show()
        listOf(360 to 640, 411 to 731, 411 to 891).forEach { (short, long) ->
            resize(short, long)
            val portrait = cell().width
            assertEquals((short - 50) / 2f, portrait.value, 1f)

            resize(long, short)
            val landscape = cell().width

            assertTrue("${long}x$short: yatay $landscape, dikey $portrait", landscape >= portrait)
        }
    }

    @Test
    fun largeFontKeepsLabelAndSelectionMarkApartInLandscape() {
        size = DpSize(640.dp, 360.dp)
        show(fontScale = 2f)

        val cell = cell()
        assertTrue("hücre ${cell.width}", cell.width >= 155.dp)
        val page = cell.width / A4_RATIO
        val label = cell.height - page - 6.dp
        assertTrue("sayfa adı tek satır değil: $label", label < 48.dp)
        val failed = compose.onAllNodesWithText("Önizleme açılamadı", useUnmergedTree = true).onFirst()
        val text = failed.layout()
        assertTrue(!text.hasVisualOverflow)
        val words = text.layoutInput.text.text
        (1 until text.lineCount).forEach { line ->
            assertEquals("kelime ortasından bölündü", ' ', words[text.getLineStart(line) - 1])
        }
        // Seçim işareti sayfanın altındaki 38 dp'yi kaplar.
        assertTrue(failed.getUnclippedBoundsInRoot().bottom <= cell.top + page - 38.dp)
    }
}
