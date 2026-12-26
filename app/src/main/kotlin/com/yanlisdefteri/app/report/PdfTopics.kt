// Sayılar punto cinsinden sayfa yerleşimidir; ad vermek okunurluk katmaz.
@file:Suppress("MagicNumber")

package com.yanlisdefteri.app.report

import android.content.res.Resources
import android.graphics.Canvas
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.RectF
import android.text.StaticLayout
import androidx.core.graphics.PathParser
import androidx.core.graphics.withTranslation
import com.yanlisdefteri.app.R
import com.yanlisdefteri.app.ui.components.HAND_RING_PATH
import com.yanlisdefteri.app.ui.theme.LightAppColors

private const val TOPIC_INDENT = 60f
private const val SHRINK = 0.9f

/** En zayıf konular bölümü. */
internal class PdfTopics(
    private val style: PdfStyle,
    private val resources: Resources,
    private val topics: List<TopicCount>,
) {
    private val colors = LightAppColors

    fun draw(
        canvas: Canvas,
        top: Float,
        bottom: Float,
    ) {
        val heading = style.text(14f, style.semibold, colors.ink)
        canvas.drawText(resources.getString(R.string.report_weak_topics), MARGIN, top + 14f, heading)
        val start = top + 24f
        if (topics.isEmpty()) {
            val paint = style.text(12f, style.regular, colors.muted)
            val empty = style.layout(resources.getString(R.string.report_no_topics), paint, CONTENT_WIDTH)
            style.draw(canvas, empty, MARGIN, start + 6f)
            return
        }
        val (scale, names) = fit(bottom - start)
        canvas.withTranslation(MARGIN, start) {
            scale(scale, scale)
            var y = 0f
            topics.zip(names).forEachIndexed { index, (topic, name) ->
                drawRow(this, y, topic.count, name, ringed = index == 0)
                drawRect(0f, y + rowHeight(name) - 0.75f, CONTENT_WIDTH / scale, y + rowHeight(name), style.fill(colors.line))
                y += rowHeight(name)
            }
        }
    }

    /** Çok uzun adlar kesilmez; blok [available] yüksekliğe sığacak kadar küçültülür. */
    fun fit(available: Float): Pair<Float, List<StaticLayout>> {
        var scale = 1f
        var names = layouts(scale)
        while (names.sumOf { rowHeight(it).toDouble() } * scale > available) {
            scale *= SHRINK
            names = layouts(scale)
        }
        return scale to names
    }

    private fun layouts(scale: Float): List<StaticLayout> =
        topics.map { style.layout(it.name, style.text(13f, style.medium, colors.ink), CONTENT_WIDTH / scale - TOPIC_INDENT) }

    private fun rowHeight(name: StaticLayout): Float = maxOf(name.height + 18f, 44f)

    private fun drawRow(
        canvas: Canvas,
        top: Float,
        count: Int,
        name: StaticLayout,
        ringed: Boolean,
    ) {
        val middle = top + rowHeight(name) / 2
        val number = style.text(17f, style.bold, colors.ink).apply { textAlign = Paint.Align.CENTER }
        canvas.drawText(count.toString(), 22f, middle + 6f, number)
        if (ringed) drawRing(canvas, RectF(1f, middle - 16f, 43f, middle + 16f))
        style.draw(canvas, name, TOPIC_INDENT, middle - name.height / 2f)
    }

    private fun drawRing(
        canvas: Canvas,
        bounds: RectF,
    ) {
        val path = PathParser.createPathFromPathData(HAND_RING_PATH)
        val matrix = Matrix().apply { setScale(bounds.width() / 100f, bounds.height() / 60f) }
        matrix.postTranslate(bounds.left, bounds.top)
        path.transform(matrix)
        val stroke = style.fill(colors.danger)
        stroke.style = Paint.Style.STROKE
        stroke.strokeWidth = 2f
        stroke.strokeCap = Paint.Cap.ROUND
        canvas.drawPath(path, stroke)
    }
}
