package com.yanlisdefteri.core.edit

import kotlinx.serialization.Serializable

@Serializable
enum class QualityVerdict { GOOD, SOFT, RETAKE }

@Serializable
enum class QualityIssue { BLURRY, GLARE, DARK, LOW_RESOLUTION, TOO_SMALL, NO_TEXT }
