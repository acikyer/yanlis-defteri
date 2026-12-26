package com.yanlisdefteri.app.ui.topics

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredHeight
import androidx.compose.foundation.layout.requiredWidth
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.yanlisdefteri.app.ui.theme.YanlisDefteriTheme
import com.yanlisdefteri.core.model.Subject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

private const val FRACTIONAL_DENSITY = 2.625f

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

    private var fontScale by mutableFloatStateOf(1f)

    private fun showOnSmallPhone(
        width: Dp = 360.dp,
        fixedDensity: Float? = null,
        screen: @Composable () -> Unit,
    ) {
        compose.setContent {
            val density = fixedDensity ?: LocalDensity.current.density
            CompositionLocalProvider(LocalDensity provides Density(density, fontScale)) {
                YanlisDefteriTheme {
                    // Uzun kutu, listedeki bütün satırların çizilmesini sağlar.
                    Box(Modifier.requiredWidth(width).requiredHeight(3000.dp)) { screen() }
                }
            }
        }
    }

    private fun assertNoSplit(
        labels: List<String>,
        scales: List<Float>,
    ) {
        scales.forEach { scale ->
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

    @Test
    fun noWordIsSplitOnASmallPhone() {
        showOnSmallPhone { TopicsScreen(content(), {}, { _, _ -> }, {}) }
        val labels =
            Subject.entries.map { it.shortName } +
                fixtureTopics.filter { it.subject == Subject.MATH }.map { it.name } +
                listOf("Kayıt yok", "Öğrenildi")

        assertNoSplit(labels, listOf(1f, 1.15f, 1.3f, 1.5f, 2f))
    }

    @Test
    fun booksTabSplitsNoWordOnASmallPhone() {
        val tests = listOf("Değerlendirme 3", "Matematik 2", "Çarpanlar")
        val book = "Değerlendirmeleri"
        showOnSmallPhone { TopicsScreen(content(tests.map { record(book = book, test = it) }), {}, { _, _ -> }, {}) }
        compose.onNodeWithText("Kitaplar").performClick()

        assertNoSplit(tests + book, listOf(1f, 1.3f, 2f))
    }

    @Test
    fun rankingSplitsNoWordOnASmallPhone() {
        val topics = fixtureTopics + TopicInfo("uzun", Subject.MATH, "Değerlendirmeleri")
        val records = topics.flatMap { records(1, it.id, it.subject) }
        showOnSmallPhone { TopicRankingScreen(content(records, topics), {}, {}) }

        assertNoSplit(topics.map { it.name }, listOf(1f, 1.3f, 2f))
    }

    @Test
    fun bannerSplitsNoWordOnASmallPhone() {
        val mistake = RepeatedMistake("uzun", "Değerlendirmeleri", 5)
        showOnSmallPhone { RepeatedMistakeBanner(mistake, {}, Modifier.padding(horizontal = 20.dp)) }

        assertNoSplit(listOf("Değerlendirmeleri konusunda bu ay 5. yanlış", "Konudaki sorulara bak"), listOf(1f, 1.3f, 2f))
    }

    private fun showAtFractionalDensity(
        widthPx: Int,
        screen: @Composable () -> Unit,
    ) {
        val width = with(Density(FRACTIONAL_DENSITY)) { widthPx.toDp() }
        showOnSmallPhone(width, FRACTIONAL_DENSITY, screen)
    }

    @Test
    fun rankingSplitsNoWordWhenEachSizeRoundsUp() {
        val topic = TopicInfo("uzun", Subject.MATH, "Değerlendirme")
        val state = content(records(1, topic.id), listOf(topic))
        showAtFractionalDensity(867) { TopicRankingScreen(state, {}, {}) }

        assertNoSplit(listOf(topic.name), listOf(1.3f))
    }

    @Test
    fun bookHeaderSplitsNoWordWhenEachSizeRoundsUp() {
        val name = "Değerlendirme"
        val state = content(listOf(record(book = name, test = "1")))
        showAtFractionalDensity(731) { TopicsScreen(state, {}, { _, _ -> }, {}) }
        compose.onNodeWithText("Kitaplar").performClick()

        assertNoSplit(listOf(name), listOf(1.3f))
    }
}
