package com.yanlisdefteri.app.ui.scan

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.yanlisdefteri.app.R
import com.yanlisdefteri.app.scan.FramePoint
import com.yanlisdefteri.app.scan.ScanNotice
import com.yanlisdefteri.app.ui.theme.AppTheme
import com.yanlisdefteri.app.ui.theme.LightAppColors

internal const val MARKERS_TAG = "scan-markers"
private const val ARM = 0.28f
private const val MARGIN = 0.08f

/** Kodun dört köşesine tasarımdaki mavi köşe işaretleri. */
@Composable
internal fun CodeMarkers(
    corners: List<FramePoint>?,
    modifier: Modifier = Modifier,
) {
    if (corners == null) return
    Canvas(modifier.testTag(MARKERS_TAG)) {
        val points = corners.map { Offset(it.x * size.width, it.y * size.height) }
        val centre = points.reduce(Offset::plus) / points.size.toFloat()
        val outer = points.map { it + (it - centre) * MARGIN }
        val path = Path()
        outer.forEachIndexed { index, corner ->
            val before = corner + (outer[(index + outer.size - 1) % outer.size] - corner) * ARM
            val after = corner + (outer[(index + 1) % outer.size] - corner) * ARM
            path.moveTo(before.x, before.y)
            path.lineTo(corner.x, corner.y)
            path.lineTo(after.x, after.y)
        }
        val stroke = Stroke(6.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
        drawPath(path, LightAppColors.brand, style = stroke)
    }
}

/** Arama sürerken yönlendirme ve son okumanın sonucu. */
@Composable
internal fun ScanHint(
    notice: ScanNotice?,
    modifier: Modifier = Modifier,
) {
    val message =
        when (notice) {
            null -> R.string.scan_searching
            ScanNotice.FOREIGN_CODE -> R.string.scan_foreign_code
            ScanNotice.NEWER_VERSION -> R.string.scan_newer_version
            ScanNotice.MISSING_QUESTION -> R.string.scan_missing_question
            ScanNotice.LOOKUP_FAILED -> R.string.scan_lookup_failed
            ScanNotice.SOLVED -> R.string.scan_recorded_solved
            ScanNotice.UNSOLVED -> R.string.scan_recorded_unsolved
        }
    Text(
        text = stringResource(message),
        style = AppTheme.typography.titleMedium,
        color = AppTheme.colors.ink,
        textAlign = TextAlign.Center,
        modifier =
            modifier
                .padding(20.dp)
                .background(AppTheme.colors.surface, RoundedCornerShape(14.dp))
                .padding(horizontal = 18.dp, vertical = 12.dp)
                .semantics { liveRegion = LiveRegionMode.Polite },
    )
}
