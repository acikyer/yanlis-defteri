package com.yanlisdefteri.core.edit

import kotlinx.serialization.Serializable

/** Coordinates are 0..1 on the upright photo (EXIF and quarter turns applied). */
@Serializable
data class NormRect(
    val left: Double,
    val top: Double,
    val right: Double,
    val bottom: Double,
)

@Serializable
data class NormPoint(
    val x: Double,
    val y: Double,
)

@Serializable
enum class ColorMode { AUTO, GRAY, COLOR }

/**
 * [crop] and [corners] are both given on the upright photo. [corners] decide the geometry; [crop] decides
 * the question: with [cropExact] false it only points at it and the edges are found from the content, with
 * [cropExact] true it is carried into the corrected plane and applied as it is, without page flattening.
 */
@Serializable
data class EditRecipe(
    val quarterTurns: Int = 0,
    val fineRotation: Double = 0.0,
    val crop: NormRect? = null,
    // a crop drawn by hand is applied as it is; otherwise it only points at the question
    val cropExact: Boolean = false,
    val corners: List<NormPoint>? = null,
    val flatten: Boolean = true,
    val shadow: Int = 70,
    val contrast: Int = 50,
    val sharpness: Int = 50,
    val erasePen: Boolean = true,
    val color: ColorMode = ColorMode.AUTO,
)
