package com.yanlisdefteri.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Matrix
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.yanlisdefteri.app.ui.theme.AppTheme

private const val GRID_ALPHA = 0.13f
private const val RING_WIDTH = 100f
private const val RING_HEIGHT = 60f

/** 100x60 görüntü alanında elle çizilmiş halka. */
internal const val HAND_RING_PATH =
    "M72 7C48 -1 12 5 5 25c-6 20 22 31 48 30 27-1 43-13 41-29C92 11 66 3 40 6"

/** Kareli defter zemini: 18 dp aralıklı ince beyaz çizgiler. */
fun Modifier.gridBackground(
    color: Color,
    cell: Dp = 18.dp,
): Modifier =
    background(color).drawBehind {
        val line = Color.White.copy(alpha = GRID_ALPHA)
        val step = cell.toPx()
        val stroke = 1.dp.toPx()
        var x = 0f
        while (x < size.width) {
            drawLine(line, Offset(x, 0f), Offset(x, size.height), stroke)
            x += step
        }
        var y = 0f
        while (y < size.height) {
            drawLine(line, Offset(0f, y), Offset(size.width, y), stroke)
            y += step
        }
    }

/** Elle çizilmiş kırmızı halka; çizgi kalınlığı boyuttan bağımsız kalır. */
@Composable
fun Modifier.handRing(
    color: Color = AppTheme.colors.danger,
    strokeWidth: Dp = 3.dp,
): Modifier =
    drawWithContent {
        drawContent()
        drawPath(ringPath(size.width, size.height), color, style = Stroke(strokeWidth.toPx(), cap = StrokeCap.Round))
    }

private fun ringPath(
    width: Float,
    height: Float,
): Path {
    val path = PathParser().parsePathString(HAND_RING_PATH).toPath()
    val matrix = Matrix()
    matrix.scale(width / RING_WIDTH, height / RING_HEIGHT)
    path.transform(matrix)
    return path
}
