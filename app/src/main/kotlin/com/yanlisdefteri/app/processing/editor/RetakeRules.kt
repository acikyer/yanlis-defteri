package com.yanlisdefteri.app.processing.editor

import com.yanlisdefteri.core.edit.QualityIssue
import com.yanlisdefteri.core.edit.QualityVerdict
import com.yanlisdefteri.core.model.RetakeReason
import com.yanlisdefteri.imaging.PhotoQuality

/** Sıra, birden çok sorun varken kullanıcıya hangisinin söyleneceğini belirler. */
private val reasons =
    listOf(
        QualityIssue.BLURRY to RetakeReason.Blurry,
        QualityIssue.GLARE to RetakeReason.Glare,
        QualityIssue.LOW_RESOLUTION to RetakeReason.LowResolution,
        QualityIssue.TOO_SMALL to RetakeReason.LowResolution,
        QualityIssue.NO_TEXT to RetakeReason.NoQuestion,
        QualityIssue.DARK to RetakeReason.Unclear,
    )

internal fun retakeReasonOf(quality: PhotoQuality): RetakeReason? {
    if (quality.verdict != QualityVerdict.RETAKE) return null
    return reasons.firstOrNull { it.first in quality.issues }?.second ?: RetakeReason.Unclear
}
