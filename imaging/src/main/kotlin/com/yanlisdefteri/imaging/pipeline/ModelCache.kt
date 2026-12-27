// Sayılar görüntü işleme eşikleridir; kullanıldıkları hesabın yanında okunur.
@file:Suppress("MagicNumber")

package com.yanlisdefteri.imaging.pipeline

import com.yanlisdefteri.imaging.page.PageSolution
import com.yanlisdefteri.imaging.page.solvePage
import org.opencv.core.Mat
import org.opencv.core.Rect
import java.security.MessageDigest

private const val CAPACITY = 4

/** Reuses the page model when exactly the same input is processed again, so history never changes a result. */
class ModelCache {
    private data class Key(
        val content: String,
        val width: Int,
        val height: Int,
        val crop: Rect,
        val focal: Double,
    )

    private val entries = LinkedHashMap<Key, PageSolution>()

    private fun digestOf(gray: Mat): String {
        val digest = MessageDigest.getInstance("SHA-256")
        val row = ByteArray(gray.cols())
        for (y in 0 until gray.rows()) {
            gray.get(y, 0, row)
            digest.update(row)
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }

    /** Tries the crop first, then a taller region of the same page when the crop has too little text. */
    @Synchronized
    fun solve(
        gray: Mat,
        crop: Rect,
        focal: Double,
    ): PageSolution? {
        val key = Key(digestOf(gray), gray.cols(), gray.rows(), crop.clone(), focal)
        return entries[key] ?: fresh(gray, crop, focal)?.also { remember(key, it) }
    }

    private fun fresh(
        gray: Mat,
        crop: Rect,
        focal: Double,
    ): PageSolution? =
        solvePage(gray, grown(crop, 0.02, 0.04, gray.cols(), gray.rows()), focal)
            ?: solvePage(gray, grown(crop, 0.05, 0.35, gray.cols(), gray.rows()), focal)
            // a question of two or three lines borrows the lines around it
            ?: solvePage(gray, grown(crop, 0.15, 1.5, gray.cols(), gray.rows()), focal)

    private fun remember(
        key: Key,
        solution: PageSolution,
    ) {
        entries[key] = solution
        while (entries.size > CAPACITY) entries.remove(entries.keys.first())
    }
}
