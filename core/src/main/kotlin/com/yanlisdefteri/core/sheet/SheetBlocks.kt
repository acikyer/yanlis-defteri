package com.yanlisdefteri.core.sheet

import com.yanlisdefteri.core.sheet.SheetMetrics as M

internal data class Block(
    val question: SheetQuestion,
    val fullWidth: Boolean,
    val imageWidth: Double,
    val imageHeight: Double,
    val sideQr: Boolean,
    val height: Double,
    val caption: String?,
    val shrunk: Boolean,
) {
    /** Numara satırı çok basık görselden yüksek olabilir. */
    val upperHeight: Double get() = maxOf(imageHeight, M.NUMBER_HEIGHT_MM)
}

internal class BlockBuilder(
    private val geometry: PageGeometry,
    private val captions: Boolean,
) {
    // Çözüm alanı düzeninde görsel, altındaki yazma boşluğuna yer bırakmak zorunda.
    private val maxHeight =
        geometry.bodyHeight - 2 * geometry.padding - if (geometry.solution) M.MIN_SOLUTION_MM else 0.0

    fun block(question: SheetQuestion): Block {
        require(question.pixelWidth > 0 && question.pixelHeight > 0) { "Görsel boyutu geçersiz." }
        val caption = question.caption?.takeIf { captions && it.isNotBlank() }
        val fit = fit(question, if (caption != null) M.CAPTION_CLEARANCE_MM + M.CAPTION_HEIGHT_MM else 0.0)
        return Block(question, fit.wide, fit.width, fit.width * fit.aspect, fit.sideQr, fit.height, caption, fit.shrunk)
    }

    private class Fit(
        val wide: Boolean,
        val width: Double,
        val aspect: Double,
        val sideQr: Boolean,
        val height: Double,
        val shrunk: Boolean,
    )

    private fun fit(
        question: SheetQuestion,
        captionBand: Double,
    ): Fit {
        val qrBand = if (question.qr) maxOf(captionBand, M.QR_CLEARANCE_MM + M.QR_MM) else captionBand
        val columnImage = geometry.blockWidth(false) - geometry.gutter
        val target = target(question, columnImage)
        val wanted = target.width
        val aspect = question.pixelHeight.toDouble() / question.pixelWidth
        val below = minOf(wanted, (maxHeight - qrBand) / aspect)
        // Boyu yüzünden sütuna sığacak kadar küçülen soru tam satır harcamaz.
        val wide = target.full && (geometry.solution || below > columnImage)
        val beside = geometry.blockWidth(wide) - geometry.gutter - M.QR_SIDE_GAP_MM - M.QR_MM
        val side = minOf(wanted, beside, (maxHeight - captionBand) / aspect)
        val sideQr = question.qr && side >= below - EPSILON
        val width = if (sideQr) side else below
        val upper = maxOf(width * aspect, M.NUMBER_HEIGHT_MM)
        val height = if (sideQr) maxOf(upper + captionBand, M.QR_MM) else upper + qrBand
        return Fit(wide, width, aspect, sideQr, height, target.overflows || width < wanted - EPSILON)
    }

    private class Target(
        val width: Double,
        val full: Boolean,
        val overflows: Boolean,
    )

    /** Boy sınırından önce görselin almak istediği genişlik. */
    private fun target(
        question: SheetQuestion,
        columnImage: Double,
    ): Target {
        val natural = naturalWidth(question)
        val full = geometry.solution || (natural != null && natural > columnImage * M.WIDEN_TOLERANCE)
        val limit = if (full) geometry.blockWidth(true) - geometry.gutter else columnImage
        val width = if (natural != null) minOf(natural, limit) else limit * minOf(question.size.factor, 1.0)
        return Target(width, full, natural != null && natural > limit * M.WIDEN_TOLERANCE)
    }

    private fun naturalWidth(question: SheetQuestion): Double? {
        val textHeight = question.textHeightPx
        if (!textHeight.isFinite() || textHeight <= 0) return null
        return question.pixelWidth * M.TARGET_TEXT_HEIGHT_MM * question.size.factor / textHeight
    }

    private companion object {
        const val EPSILON = 1e-6
    }
}
