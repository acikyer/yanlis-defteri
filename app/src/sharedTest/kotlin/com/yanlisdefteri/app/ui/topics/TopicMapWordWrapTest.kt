package com.yanlisdefteri.app.ui.topics

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.requiredWidth
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.yanlisdefteri.app.ui.theme.YanlisDefteriTheme
import com.yanlisdefteri.core.model.Subject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class TopicMapWordWrapTest {
    @get:Rule
    val compose = createComposeRule()

    private fun splitWords(node: SemanticsNodeInteraction): List<String> {
        val layouts = mutableListOf<TextLayoutResult>()
        assertEquals(true, node.fetchSemanticsNode().config[SemanticsActions.GetTextLayoutResult].action?.invoke(layouts))
        val layout = layouts.single()
        val text = layout.layoutInput.text.text
        return (0 until layout.lineCount - 1)
            .map { layout.getLineEnd(it) }
            .filterNot { text[it - 1].isWhitespace() || text[it].isWhitespace() }
            .map { "${text.substring(0, it)}|${text.substring(it)}" }
    }

    @Test
    fun noWordIsSplitOnASmallPhone() {
        var fontScale by mutableFloatStateOf(1f)
        compose.setContent {
            val density = LocalDensity.current.density
            CompositionLocalProvider(LocalDensity provides Density(density, fontScale)) {
                YanlisDefteriTheme {
                    Box(Modifier.requiredWidth(360.dp)) { TopicsScreen(content(), {}, { _, _ -> }, {}) }
                }
            }
        }
        val labels =
            Subject.entries.map { it.shortName } +
                fixtureTopics.filter { it.subject == Subject.MATH }.map { it.name } +
                listOf("Kayıt yok", "Öğrenildi")

        listOf(1f, 1.15f, 1.3f, 1.5f, 2f).forEach { scale ->
            compose.runOnIdle { fontScale = scale }
            val split =
                labels.flatMap { label ->
                    val nodes = compose.onAllNodesWithText(label, useUnmergedTree = true)
                    val count = nodes.fetchSemanticsNodes().size
                    assertTrue(label, count > 0)
                    (0 until count).flatMap { splitWords(nodes[it]) }
                }
            assertTrue("$scale: $split", split.isEmpty())
        }
    }
}
