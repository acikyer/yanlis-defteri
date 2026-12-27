package com.yanlisdefteri.app.camera

private const val QUARTER = 90
private const val HALF = 180
private const val THREE_QUARTERS = 270
private const val BYTE_MASK = 0xFF
private const val MEAN_STEP = 3

/** Sensörden gelen ham luma düzlemi; [rotationDegrees] dik görüntü için saat yönündeki dönüştür. */
class LumaPlane(
    val bytes: ByteArray,
    val width: Int,
    val height: Int,
    val rowStride: Int,
    val rotationDegrees: Int,
)

/** Sensör luma düzlemini dik çevirip aynı tamponda tutar. */
class LumaImage {
    var width = 0
        private set
    var height = 0
        private set
    var pixels = ByteArray(0)
        private set

    fun load(plane: LumaPlane) {
        val rotation = plane.rotationDegrees
        val sideways = rotation == QUARTER || rotation == THREE_QUARTERS
        width = if (sideways) plane.height else plane.width
        height = if (sideways) plane.width else plane.height
        if (pixels.size != width * height) pixels = ByteArray(width * height)
        val source = plane.bytes
        val rowStride = plane.rowStride
        val lastRow = (plane.height - 1) * rowStride
        val lastColumn = plane.width - 1
        when (rotation) {
            QUARTER -> copy(source, lastRow, -rowStride, 1)
            HALF -> copy(source, lastRow + lastColumn, -1, -rowStride)
            THREE_QUARTERS -> copy(source, lastColumn, rowStride, -1)
            else -> copy(source, 0, 1, rowStride)
        }
    }

    private fun copy(
        source: ByteArray,
        base: Int,
        stepX: Int,
        stepY: Int,
    ) {
        var target = 0
        for (y in 0 until height) {
            var index = base + y * stepY
            for (x in 0 until width) {
                pixels[target++] = source[index]
                index += stepX
            }
        }
    }

    fun at(
        x: Int,
        y: Int,
    ): Int = pixels[y * width + x].toInt() and BYTE_MASK

    fun meanBrightness(): Int {
        var sum = 0L
        var count = 0
        for (index in pixels.indices step MEAN_STEP) {
            sum += pixels[index].toInt() and BYTE_MASK
            count++
        }
        return if (count == 0) 0 else (sum / count).toInt()
    }
}
