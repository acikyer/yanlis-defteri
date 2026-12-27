package com.yanlisdefteri.app.e2e.display

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.text.TextLayoutResult
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.yanlisdefteri.app.ui.edit.CropScreenFixture
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/** Kırpma panelinin düğmelerinde sözcük ortadan bölünmez. */
@RunWith(AndroidJUnit4::class)
class CropButtonWrapTest : CropScreenFixture() {
    private fun assertNoSplitWord(
        label: String,
        scale: Float,
    ) {
        val layouts = mutableListOf<TextLayoutResult>()
        val node = compose.onNodeWithText(label, useUnmergedTree = true).fetchSemanticsNode()
        assertEquals(true, node.config[SemanticsActions.GetTextLayoutResult].action?.invoke(layouts))
        val layout = layouts.single()

        assertEquals("Yazı ölçeği uygulanmadı", scale, layout.layoutInput.density.fontScale)
        val ends = (0 until layout.lineCount - 1).map { layout.getLineEnd(it) }
        assertTrue("$scale ölçeğinde $label bölündü: $ends", ends.all { label[it - 1].isWhitespace() })
    }

    private fun assertButtonsAtEveryScale() {
        show()

        listOf(1f, 1.15f, 1.2f, 1.3f, 1.5f, 1.8f, 2f).forEach { scale ->
            compose.runOnIdle { host.fontScale = scale }

            assertNoSplitWord("Çerçeve ekle", scale)
            assertNoSplitWord("Çerçeveyi sil", scale)
        }
    }

    @Test
    @Config(qualifiers = "w360dp-h640dp-xhdpi")
    fun portrait() = assertButtonsAtEveryScale()

    @Test
    @Config(qualifiers = "w640dp-h360dp-land-xhdpi")
    fun landscape() = assertButtonsAtEveryScale()

    @Test
    @Config(qualifiers = "w360dp-h340dp-land-xhdpi")
    fun splitScreen() = assertButtonsAtEveryScale()
}
