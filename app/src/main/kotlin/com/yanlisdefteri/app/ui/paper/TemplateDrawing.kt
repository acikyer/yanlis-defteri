@file:Suppress("MagicNumber") // Koordinatlar tasarımdaki 70x99 küçük kâğıt çiziminin kendisidir.

package com.yanlisdefteri.app.ui.paper

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.scale
import com.yanlisdefteri.app.paper.PaperTemplate

private const val VIEW_WIDTH = 70f

internal fun DrawScope.drawTemplate(template: PaperTemplate) {
    val factor = size.width / VIEW_WIDTH
    scale(factor, factor, Offset.Zero) {
        block(8f, 6f, 30f, 3f, PaperColors.textBlock)
        when (template) {
            PaperTemplate.TWO_COLUMNS -> twoColumns()
            PaperTemplate.SOLUTION_SPACE -> solutionSpace()
            PaperTemplate.CUT_CARDS -> cutCards()
        }
    }
}

private fun DrawScope.block(
    x: Float,
    y: Float,
    width: Float,
    height: Float,
    color: Color,
) = drawRect(color, Offset(x, y), Size(width, height))

private fun DrawScope.lines(
    x: Float,
    width: Float,
    vararg tops: Float,
) = tops.forEach { block(x, it, width, 2f, PaperColors.textBlock) }

private fun DrawScope.picture(
    x: Float,
    y: Float,
    width: Float,
    height: Float,
) = block(x, y, width, height, PaperColors.pictureBlock)

private fun DrawScope.twoColumns() {
    lines(8f, 24f, 14f, 37f, 50f, 73f)
    picture(8f, 19f, 14.4f, 14f)
    picture(8f, 55f, 14.4f, 14f)
    lines(38f, 24f, 14f, 45f, 58f, 81f)
    picture(38f, 19f, 14.4f, 22f)
    picture(38f, 63f, 14.4f, 14f)
}

private fun DrawScope.solutionSpace() {
    lines(8f, 54f, 14f, 35f, 62f, 77f)
    picture(8f, 19f, 32.4f, 12f)
    picture(8f, 67f, 32.4f, 6f)
    listOf(50f, 56f, 88f).forEach { drawLine(PaperColors.pictureBlock, Offset(8f, it), Offset(62f, it), 1f) }
}

private fun DrawScope.cutCards() {
    val dash = PathEffect.dashPathEffect(floatArrayOf(3f, 3f))
    drawLine(PaperColors.cut, Offset(35f, 10f), Offset(35f, 94f), 1f, pathEffect = dash)
    drawLine(PaperColors.cut, Offset(4f, 50f), Offset(66f, 50f), 1f, pathEffect = dash)
    listOf(8f, 41f).forEach { x ->
        lines(x, 22f, 14f, 37f, 58f, 81f)
        picture(x, 19f, 13.2f, 14f)
        picture(x, 63f, 13.2f, 14f)
    }
}
