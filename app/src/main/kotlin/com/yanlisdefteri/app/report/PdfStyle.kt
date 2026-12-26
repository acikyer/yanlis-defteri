package com.yanlisdefteri.app.report

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Typeface
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.core.content.res.ResourcesCompat
import androidx.core.graphics.withTranslation
import com.yanlisdefteri.app.R

/** PDF çizim bölümlerinin ortak yazı tipi ve boya araçları. */
internal class PdfStyle(
    private val context: Context,
) {
    val regular = font(R.font.lexend_regular)
    val medium = font(R.font.lexend_medium)
    val semibold = font(R.font.lexend_semibold)
    val bold = font(R.font.lexend_bold)

    fun text(
        size: Float,
        face: Typeface,
        color: Color,
    ): TextPaint =
        TextPaint(Paint.ANTI_ALIAS_FLAG or Paint.SUBPIXEL_TEXT_FLAG or Paint.LINEAR_TEXT_FLAG).also {
            it.textSize = size
            it.typeface = face
            it.color = color.toArgb()
        }

    fun fill(color: Color): Paint = Paint(Paint.ANTI_ALIAS_FLAG).also { it.color = color.toArgb() }

    fun layout(
        value: String,
        paint: TextPaint,
        width: Float,
    ): StaticLayout =
        StaticLayout.Builder
            .obtain(value, 0, value.length, paint, width.toInt())
            .setAlignment(Layout.Alignment.ALIGN_NORMAL)
            .setIncludePad(false)
            .build()

    fun draw(
        canvas: Canvas,
        layout: StaticLayout,
        x: Float,
        y: Float,
    ) {
        canvas.withTranslation(x, y) { layout.draw(this) }
    }

    private fun font(id: Int): Typeface = checkNotNull(ResourcesCompat.getFont(context, id)) { "Yazı tipi yüklenemedi" }
}
