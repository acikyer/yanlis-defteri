package com.yanlisdefteri.app.ui.topics

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Dp

private const val MAX_COLUMNS = 3
private val whitespace = Regex("\\s+")

/** Ölçüler pikseldir; hiçbiri sığmıyorsa tek sütun. */
internal fun columnsThatFit(
    widestWord: Int,
    available: Int,
    gap: Int,
    padding: Int,
): Int = (MAX_COLUMNS downTo 2).firstOrNull { (available - gap * (it - 1)) / it - 2 * padding >= widestWord } ?: 1

@Composable
internal fun rememberColumns(
    labels: List<String>,
    style: TextStyle,
    available: Int,
    gap: Dp,
    padding: Dp,
): Int {
    val widest = rememberWidestWord(labels, style)
    return with(LocalDensity.current) { columnsThatFit(widest, available, gap.roundToPx(), padding.roundToPx()) }
}

/** Ölçü pikseldir. */
@Composable
internal fun rememberWidestWord(
    labels: List<String>,
    style: TextStyle,
): Int {
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    return remember(measurer, density, labels, style) {
        labels
            .flatMap { it.split(whitespace) }
            .maxOfOrNull { measurer.measure(it, style, softWrap = false, maxLines = 1).size.width } ?: 0
    }
}
