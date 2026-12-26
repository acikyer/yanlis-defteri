// Sayılar görüntü işleme eşikleridir; kullanıldıkları hesabın yanında okunur.
@file:Suppress("MagicNumber")

package com.yanlisdefteri.imaging.pipeline

import com.yanlisdefteri.imaging.ops.bytes
import com.yanlisdefteri.imaging.page.PageSolution
import com.yanlisdefteri.imaging.page.solvePage
import org.opencv.core.Mat
import org.opencv.core.Rect
import org.opencv.core.Size
import org.opencv.imgproc.Imgproc

private const val CAPACITY = 4

/** Reuses the page model of a photo for further questions cut from the same region. */
class ModelCache {
    private data class Key(
        val content: Int,
        val width: Int,
        val height: Int,
        val focal: Double,
    )

    private val entries = LinkedHashMap<Key, MutableList<PageSolution>>()

    private fun keyOf(
        gray: Mat,
        focal: Double,
    ): Key {
        val thumb = Mat()
        Imgproc.resize(gray, thumb, Size(64.0, 64.0), 0.0, 0.0, Imgproc.INTER_AREA)
        val key = Key(thumb.bytes().contentHashCode(), gray.cols(), gray.rows(), focal)
        thumb.release()
        return key
    }

    private fun covers(
        outer: Rect,
        inner: Rect,
    ): Boolean {
        val slack = 0.02 * inner.height
        return outer.x <= inner.x + slack && outer.y <= inner.y + slack &&
            outer.x + outer.width >= inner.x + inner.width - slack &&
            outer.y + outer.height >= inner.y + inner.height - slack
    }

    /** Tries the crop first, then a taller region of the same page when the crop has too little text. */
    @Synchronized
    fun solve(
        gray: Mat,
        crop: Rect,
        focal: Double,
    ): PageSolution? {
        val key = keyOf(gray, focal)
        return entries[key]?.firstOrNull { covers(it.region, crop) }
            ?: fresh(gray, crop, focal)?.also { remember(key, it) }
    }

    private fun fresh(
        gray: Mat,
        crop: Rect,
        focal: Double,
    ): PageSolution? =
        solvePage(gray, grown(crop, 0.02, 0.04, gray.cols(), gray.rows()), focal)
            ?: solvePage(gray, grown(crop, 0.05, 0.35, gray.cols(), gray.rows()), focal)

    private fun remember(
        key: Key,
        solution: PageSolution,
    ) {
        entries.getOrPut(key) { ArrayList() }.add(solution)
        while (entries.size > CAPACITY) entries.remove(entries.keys.first())
    }
}
