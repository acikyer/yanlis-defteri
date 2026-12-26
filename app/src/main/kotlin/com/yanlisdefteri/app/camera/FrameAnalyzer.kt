package com.yanlisdefteri.app.camera

import kotlin.math.abs

private const val DARK_MEAN = 60
private const val SATURATED = 250
private const val WHITE_PAPER = 248
private const val PAPER_PERCENTILE = 0.3f
private const val GLARE_RATIO = 0.03f
private const val MAX_SKEW_OK = 8
private const val LEVELS = 256

/** 200 dpi'de 4,5 mm yaklaşık 35 pikseldir; üst sınır uyarının titremesini önler. */
private const val SMALL_PITCH = 35f
private const val ENOUGH_PITCH = 40f

/** Tek iş parçacığından çağrılır; tamponlarını kareler arasında yeniden kullanır. */
class FrameAnalyzer {
    private val image = LumaImage()
    private val ink = InkPoints()
    private val layout = TextLayout()
    private val levels = IntArray(LEVELS)
    private var small = false

    /** [captureLongSide] çekilecek fotoğrafın uzun kenarıdır; yazı boyu ona ölçeklenir. */
    fun analyze(
        plane: LumaPlane,
        captureLongSide: Int,
    ): FrameReport {
        image.load(plane)
        if (image.meanBrightness() < DARK_MEAN) return report(FrameHint.DARK, null)
        ink.extract(image)
        val block = layout.find(ink, image.width, image.height)
        return report(if (block == null) FrameHint.NO_TEXT else judge(block, captureLongSide), block)
    }

    private fun judge(
        block: TextBlock,
        captureLongSide: Int,
    ): FrameHint {
        val scale = captureLongSide.toFloat() / maxOf(image.width, image.height)
        small = block.linePitch * scale < if (small) ENOUGH_PITCH else SMALL_PITCH
        return when {
            hasGlare() -> FrameHint.GLARE
            small -> FrameHint.SMALL_TEXT
            abs(block.skewDegrees) > MAX_SKEW_OK -> FrameHint.TILTED
            else -> FrameHint.READY
        }
    }

    private fun report(
        hint: FrameHint,
        block: TextBlock?,
    ) = FrameReport(hint, block?.corners.orEmpty(), image.width, image.height)

    /** Yazının yayıldığı alanda kağıttan parlak, doygun bölge varsa parlama sayılır. */
    private fun hasGlare(): Boolean {
        var left = image.width
        var top = image.height
        var right = 0
        var bottom = 0
        for (i in 0 until ink.size) {
            left = minOf(left, ink.xs[i])
            right = maxOf(right, ink.xs[i])
            top = minOf(top, ink.ys[i])
            bottom = maxOf(bottom, ink.ys[i])
        }
        levels.fill(0)
        for (y in top..bottom) {
            for (x in left..right) levels[image.at(x, y)]++
        }
        val area = (right - left + 1) * (bottom - top + 1)
        var seen = 0
        var paper = 0
        while (paper < LEVELS - 1 && seen + levels[paper] < area * PAPER_PERCENTILE) seen += levels[paper++]
        var saturated = 0
        for (level in SATURATED until LEVELS) saturated += levels[level]
        return paper < WHITE_PAPER && saturated > area * GLARE_RATIO
    }
}
