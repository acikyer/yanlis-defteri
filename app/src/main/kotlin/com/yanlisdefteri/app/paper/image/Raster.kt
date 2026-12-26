package com.yanlisdefteri.app.paper.image

private const val CHANNEL = 0xFF
private const val RED_SHIFT = 16
private const val GREEN_SHIFT = 8
private const val RED_WEIGHT = 299
private const val GREEN_WEIGHT = 587
private const val BLUE_WEIGHT = 114
private const val WEIGHT_TOTAL = 1000

/** Uzun döngüler satır bloklarında çağırır; iptal edilen iş burada kesilir. */
typealias Checkpoint = () -> Unit

private const val CHECK_ROWS = 64

internal fun Checkpoint.atRow(row: Int) {
    if (row % CHECK_ROWS == 0) invoke()
}

/** Saydamlığı beyaz zemine indirilmiş, satır satır 0xRRGGBB pikseller. */
class Raster(
    val width: Int,
    val height: Int,
    val pixels: IntArray,
)

internal fun red(color: Int): Int = color shr RED_SHIFT and CHANNEL

internal fun green(color: Int): Int = color shr GREEN_SHIFT and CHANNEL

internal fun blue(color: Int): Int = color and CHANNEL

internal fun rgb(
    red: Int,
    green: Int,
    blue: Int,
): Int = (red shl RED_SHIFT) or (green shl GREEN_SHIFT) or blue

internal fun luminance(color: Int): Int =
    (red(color) * RED_WEIGHT + green(color) * GREEN_WEIGHT + blue(color) * BLUE_WEIGHT) / WEIGHT_TOTAL

internal fun chroma(color: Int): Int = maxOf(red(color), green(color), blue(color)) - minOf(red(color), green(color), blue(color))
