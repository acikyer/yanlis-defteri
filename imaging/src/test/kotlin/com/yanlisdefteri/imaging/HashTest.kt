package com.yanlisdefteri.imaging

import com.yanlisdefteri.core.edit.EditRecipe
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.opencv.core.Mat
import java.awt.Color

/** The score from which the app calls two questions the same; kept equal to its duplicate threshold. */
private const val SAME_FROM = 0.1

private val AGAIN = Shot(angle = -4.0, pitch = -5.0, curl = 35.0, shade = 0.15, seed = 99)

class HashTest {
    private val engine = Engines.engine

    private fun photograph(
        page: Mat,
        shot: Shot = Shot(),
    ): Mat = engine.process(PhotoInput(shoot(page, shot), 26.0), EditRecipe()).image

    private fun hashOf(
        page: Mat,
        shot: Shot = Shot(),
    ): ByteArray = engine.contentHash(photograph(page, shot))

    private fun assertSame(
        name: String,
        a: ByteArray,
        b: ByteArray,
    ) {
        val score = engine.similarity(a, b)
        println("same $name $score")
        assertTrue("$name $score", score >= SAME_FROM)
    }

    private fun assertDifferent(
        name: String,
        first: Mat,
        second: Mat,
    ) {
        val firsts = listOf(hashOf(first), hashOf(first, AGAIN))
        val seconds = listOf(hashOf(second), hashOf(second, AGAIN))
        val score = firsts.maxOf { a -> seconds.maxOf { b -> maxOf(engine.similarity(a, b), engine.similarity(b, a)) } }
        println("different $name $score")
        assertTrue("$name $score", score < SAME_FROM)
    }

    @Test
    fun hashMatchesItself() {
        val hash = engine.contentHash(textPage())
        assertEquals(1.0, engine.similarity(hash, hash.copyOf()), 0.0)
    }

    @Test
    fun aSquaredPageAndItsCutCopyKeepTheStrongestPointsAndStayReadable() {
        val page =
            canvas(height = 2000) {
                for (x in 0 until PAGE_WIDTH step 20) fillRect(x, 0, 3, 2000)
                for (y in 0 until 2000 step 20) fillRect(0, y, PAGE_WIDTH, 3)
                color = Color.WHITE
                fillRect(40, 60, PAGE_WIDTH - 80, 500)
                color = Color.BLACK
                paragraph(SENTENCES, 110)
            }
        for (copy in listOf(page, page.submat(10, page.rows() - 15, 20, page.cols() - 10))) {
            val hash = engine.contentHash(copy)
            assertTrue("${hash.size}", hash.size <= 1 + 400 * 36)
            assertEquals(1.0, engine.similarity(hash, hash.copyOf()), 0.0)
        }
    }

    @Test
    fun emptyBrokenAndOldHashesMatchNothing() {
        val hash = engine.contentHash(textPage())
        val blank = engine.contentHash(canvas {})
        val old = ByteArray(32) { 7 }
        val otherVersion = hash.copyOf().also { it[0] = 1 }
        for (bad in listOf(ByteArray(0), byteArrayOf(5), blank, old, otherVersion, hash.copyOf(hash.size - 1))) {
            assertEquals(0.0, engine.similarity(hash, bad), 0.0)
            assertEquals(0.0, engine.similarity(bad, hash), 0.0)
            assertEquals(0.0, engine.similarity(bad, bad), 0.0)
        }
    }

    @Test
    fun twoPhotosOfOneQuestionAreTheSame() {
        val pages = listOf(marketQuestion(), stationeryTable(), triangleQuestion(), figurePage())
        pages.forEachIndexed { i, page -> assertSame("photo $i", hashOf(page), hashOf(page, AGAIN)) }
    }

    @Test
    fun aDifferentlyCroppedPhotoOfTheQuestionIsTheSame() {
        val full = hashOf(marketQuestion())
        assertSame("neighbours", full, hashOf(marketQuestion(neighbours = true), AGAIN))
        for (page in listOf(marketQuestion(), stationeryTable(), cityTable(), circleQuestion())) {
            val image = photograph(page, AGAIN)
            val cut = image.submat(0, image.rows() * 9 / 10, image.cols() * 7 / 100, image.cols())
            assertSame("cut", hashOf(page), engine.contentHash(cut))
        }
    }

    @Test
    fun textQuestionsSetTheSameWayAreDifferent() = assertDifferent("text", marketQuestion(), gardenQuestion())

    @Test
    fun oneTableSkeletonWithOtherContentIsDifferent() = assertDifferent("table", stationeryTable(), cityTable())

    @Test
    fun otherFiguresAreDifferent() = assertDifferent("figure", triangleQuestion(), circleQuestion())
}
