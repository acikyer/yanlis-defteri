// Sayılar görüntü işleme eşikleridir; kullanıldıkları hesabın yanında okunur.
@file:Suppress("MagicNumber")

package com.yanlisdefteri.imaging.text

import com.yanlisdefteri.imaging.ops.median
import com.yanlisdefteri.imaging.ops.resized
import com.yanlisdefteri.imaging.ops.toGray
import com.yanlisdefteri.imaging.ops.withMats
import org.opencv.core.Mat

private const val PROBE_SIDE = 1000.0
private const val LARGEST_HEIGHT = 56.0
private const val WORKING_HEIGHT = 36.0
private const val MIN_EVIDENCE = 12

/** At most 1: the factor that brings the print of [image] into the letter sizes the text finder knows. */
fun textScale(image: Mat): Double =
    withMats { m ->
        val gray = m.track(toGray(image))
        val shrink = minOf(1.0, PROBE_SIDE / maxOf(gray.cols(), gray.rows()))
        val small = m.track(resized(gray, shrink))
        val letters =
            blobs(m.track(inkMask(small))).filter {
                val fill = it.area.toDouble() / (it.w * it.h)
                // near square marks only, so that the answer is the same for a photo lying on its side
                val long = maxOf(it.w, it.h)
                long >= 5 && long < small.rows() / 5 && minOf(it.w, it.h) > 0.4 * long && fill > 0.18 && fill < 0.95
            }
        if (letters.size < MIN_EVIDENCE) return@withMats 1.0
        val height = median(DoubleArray(letters.size) { maxOf(letters[it].w, letters[it].h).toDouble() }) / shrink
        if (height > LARGEST_HEIGHT) WORKING_HEIGHT / height else 1.0
    }
