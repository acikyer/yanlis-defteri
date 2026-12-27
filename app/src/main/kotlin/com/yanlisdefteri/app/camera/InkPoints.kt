package com.yanlisdefteri.app.camera

private const val RADIUS = 7
private const val MIN_BACKGROUND = 50
private const val MIN_CONTRAST = 14
private const val INK_PERCENT = 85
private const val PERCENT = 100
private const val MIN_NEIGHBOURS = 2
private const val BORDER = 3

/** Yerel ortalamadan belirgin koyu pikselleri (yazı) toplar; tamponlar kareler arasında yeniden kullanılır. */
class InkPoints {
    var size = 0
        private set
    var xs = IntArray(0)
        private set
    var ys = IntArray(0)
        private set
    private var integral = IntArray(0)
    private var mask = BooleanArray(0)
    private var shape = 0 to 0

    fun extract(image: LumaImage) {
        val width = image.width
        val height = image.height
        // Alan aynı kalıp en-boy değişirse integral'in sıfır kenarında eski toplamlar kalır.
        if (shape != width to height) {
            shape = width to height
            mask = BooleanArray(width * height)
            integral = IntArray((width + 1) * (height + 1))
            xs = IntArray(width * height)
            ys = IntArray(width * height)
        }
        buildIntegral(image)
        for (y in 0 until height) {
            for (x in 0 until width) mask[y * width + x] = isInk(image, x, y)
        }
        collect(width, height)
    }

    private fun buildIntegral(image: LumaImage) {
        val stride = image.width + 1
        for (y in 0 until image.height) {
            var row = 0
            for (x in 0 until image.width) {
                row += image.at(x, y)
                integral[(y + 1) * stride + x + 1] = integral[y * stride + x + 1] + row
            }
        }
    }

    private fun isInk(
        image: LumaImage,
        x: Int,
        y: Int,
    ): Boolean {
        val stride = image.width + 1
        val left = maxOf(x - RADIUS, 0)
        val right = minOf(x + RADIUS + 1, image.width)
        val top = maxOf(y - RADIUS, 0)
        val bottom = minOf(y + RADIUS + 1, image.height)
        val sum =
            integral[bottom * stride + right] - integral[top * stride + right] -
                integral[bottom * stride + left] + integral[top * stride + left]
        val mean = sum / ((right - left) * (bottom - top))
        val value = image.at(x, y)
        return mean > MIN_BACKGROUND && mean - value > MIN_CONTRAST && value * PERCENT < mean * INK_PERCENT
    }

    /** Tek başına kalan sensör gürültüsü yazı sayılmaz. */
    private fun collect(
        width: Int,
        height: Int,
    ) {
        size = 0
        for (y in BORDER until height - BORDER) {
            for (x in BORDER until width - BORDER) {
                val index = y * width + x
                if (mask[index] && neighbours(index, width) >= MIN_NEIGHBOURS) {
                    xs[size] = x
                    ys[size] = y
                    size++
                }
            }
        }
    }

    private fun neighbours(
        index: Int,
        width: Int,
    ): Int {
        var count = 0
        for (row in -width..width step width) {
            for (column in -1..1) {
                if ((row != 0 || column != 0) && mask[index + row + column]) count++
            }
        }
        return count
    }
}
