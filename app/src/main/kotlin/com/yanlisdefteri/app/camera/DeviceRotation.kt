package com.yanlisdefteri.app.camera

// `Surface.ROTATION_*` değerleri; dosya Android'siz test edilsin diye burada yinelenir.
private const val UPRIGHT = 0
private const val TURNED_LEFT = 1
private const val UPSIDE_DOWN = 2
private const val TURNED_RIGHT = 3

private const val EIGHTH = 45
private const val QUARTER = 90
private const val QUARTERS = 4
private const val FULL = 360

private val rotations = intArrayOf(UPRIGHT, TURNED_RIGHT, UPSIDE_DOWN, TURNED_LEFT)

/** `OrientationEventListener` açısını `Surface.ROTATION_*` değerine çevirir; bilinmeyen açıda null döner. */
fun surfaceRotationFor(orientationDegrees: Int): Int? =
    orientationDegrees.takeIf { it in 0 until FULL }?.let { rotations[(it + EIGHTH) / QUARTER % QUARTERS] }
