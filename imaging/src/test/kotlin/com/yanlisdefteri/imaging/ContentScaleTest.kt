package com.yanlisdefteri.imaging

import com.yanlisdefteri.core.edit.EditRecipe
import com.yanlisdefteri.core.edit.NormPoint
import com.yanlisdefteri.core.edit.NormRect
import com.yanlisdefteri.imaging.block.polygonHolds
import com.yanlisdefteri.imaging.ops.owned
import com.yanlisdefteri.imaging.ops.releaseOnFailure
import com.yanlisdefteri.imaging.ops.resized
import com.yanlisdefteri.imaging.pipeline.trimToInk
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.opencv.core.CvType
import org.opencv.core.Mat
import org.opencv.core.MatOfPoint2f
import org.opencv.core.Point
import org.opencv.core.Size
import org.opencv.imgproc.Imgproc

private const val LIMIT = 4_600_000L
private val WHOLE = listOf(NormPoint(0.0, 0.0), NormPoint(1.0, 0.0), NormPoint(1.0, 1.0), NormPoint(0.0, 1.0))
private val UPPER_HALF = NormRect(0.0, 0.0, 1.0, 0.45)
private val WIDE = NormRect(0.0, 0.0, 1.0, 0.95)

private fun sized(
    image: Mat,
    width: Int,
    height: Int,
): Mat {
    val out = Mat()
    Imgproc.resize(image, out, Size(width.toDouble(), height.toDouble()), 0.0, 0.0, Imgproc.INTER_CUBIC)
    return out
}

/** Light fills, very large and very close photos, corners with a crop, and failing calls. */
class ContentScaleTest {
    private val engine = Engines.engine

    private fun tinted(image: Mat) = countPixels(image) { b, g, r -> maxOf(b, g, r) - minOf(b, g, r) in 12..90 }

    @Test
    fun paleFillsSurviveOnRenderedPagesAndAreNotCutOff() {
        for (fill in listOf(java.awt.Color(255, 250, 200), java.awt.Color(225, 245, 255))) {
            val page =
                canvas {
                    paragraph(SENTENCES.take(3), 200)
                    color = fill
                    fillRect(200, 500, 900, 400)
                }
            val result = engine.process(PhotoInput(page, null), EditRecipe()).image
            assertTrue("$fill pale=${tinted(result)}", tinted(result) >= 900 * 400 * 0.98)
            assertTrue("$fill rows=${result.rows()}", result.rows() >= 730)
        }
    }

    @Test
    fun paleFillsAtTheBottomOfAPhotoAreNotCutOff() {
        for (fill in listOf(java.awt.Color(255, 250, 200), java.awt.Color(225, 245, 255))) {
            val page =
                canvas {
                    paragraph(SENTENCES, 110)
                    color = fill
                    fillRect(100, 640, 900, 300)
                }
            val result = engine.process(PhotoInput(shoot(page), 26.0), EditRecipe()).image
            val expected = 900.0 * 300 / (PAGE_WIDTH * PAGE_HEIGHT)
            val share = tinted(result).toDouble() / result.total()
            assertTrue("$fill share=$share of $expected", share > expected * 0.8)
        }
    }

    @Test
    fun cornersGiveTheGeometryAndTheCropPicksTheQuestion() {
        val photo = PhotoInput(shoot(textPage(), Shot(angle = 0.0, pitch = 0.0, curl = 0.0)), 26.0)
        for (bend in listOf(true, false)) {
            val recipe = EditRecipe(corners = WHOLE, flatten = bend)
            val whole = engine.process(photo, recipe)
            val part = engine.process(photo, recipe.copy(crop = UPPER_HALF))
            val exact = engine.process(photo, recipe.copy(crop = UPPER_HALF, cropExact = true))
            val rows = whole.image.rows()
            assertTrue("bend=$bend ${part.image.rows()} of $rows", part.image.rows() < 0.65 * rows)
            assertEquals("bend=$bend", 0.45 * 1400, exact.image.rows().toDouble(), 3.0)
            assertEquals("bend=$bend", 1800.0, exact.image.cols().toDouble(), 3.0)
        }
    }

    @Test
    fun hugePhotosStayWithinTheOutputLimitAndKeepTheirDpi() {
        val small = shoot(textPage())
        val reference = engine.process(PhotoInput(small, 26.0), EditRecipe())
        for ((width, height) in listOf(8660 to 5773, 8100 to 6300)) {
            val big = sized(small, width, height)
            val recipes =
                listOf(
                    EditRecipe(),
                    EditRecipe(cropExact = true),
                    EditRecipe(corners = WHOLE, cropExact = true),
                    EditRecipe(corners = WHOLE, flatten = false),
                )
            for (recipe in recipes) {
                val result = engine.process(PhotoInput(big, 26.0), recipe)
                assertTrue("$width $recipe ${result.image.size()}", result.image.total() <= LIMIT)
                val dpi = reference.sourceDpi * width / small.cols()
                assertTrue("$width $recipe dpi=${result.sourceDpi} want=$dpi", result.sourceDpi in dpi * 8 / 10..dpi * 12 / 10)
                result.image.release()
            }
            big.release()
        }
    }

    @Test
    fun hugeRenderedPageIsAlsoLimited() {
        val big = sized(textPage(), 8100, 6300)
        for (recipe in listOf(EditRecipe(), EditRecipe(crop = UPPER_HALF), EditRecipe(crop = WIDE, cropExact = true))) {
            val result = engine.process(PhotoInput(big, null), recipe)
            assertTrue("$recipe ${result.image.size()}", result.image.total() <= LIMIT)
            result.image.release()
        }
        big.release()
    }

    @Test
    fun closeUpsWithVeryLargeLettersAreStillRead() {
        val page = canvas(700, 500) { paragraph(listOf("Aşağıdaki ifadelerden", "hangisi doğrudur?"), 150) }
        val close = resized(page, 5.0)
        val photo = PhotoInput(close, null)
        val regions = engine.proposeRegions(photo, 0)
        assertTrue("$regions", regions.size == 1 && regions[0].bottom < 0.6 && regions[0].right < 0.99)
        val snapped = engine.snapCrop(photo, 0, NormRect(0.0, 0.0, 1.0, 1.0))
        assertTrue("$snapped", snapped.bottom < 0.6)
        val quality = engine.measure(photo)
        assertTrue("$quality", quality.estimatedDpi > 900)
        val result = engine.process(photo, EditRecipe())
        assertTrue("${result.sourceDpi} ${result.textHeightPx}", result.sourceDpi > 900 && result.textHeightPx < 80)
    }

    @Test
    fun closeUpsInsideABoxKeepTheirChoices() {
        val page =
            canvas(700, 500) {
                paragraph(listOf("Aşağıdaki ifadelerden", "hangisi doğrudur?"), 150)
                drawString("A) 3    B) 4    C) 5", LEFT, 300)
            }
        val close = resized(page, 5.0)
        val box = NormRect(0.0, 0.1, 1.0, 0.75)
        for (focal in listOf(null, 26.0)) {
            val result = engine.process(PhotoInput(close, focal), EditRecipe(crop = box))
            val shape = result.image.rows().toDouble() / result.image.cols()
            assertTrue("$focal shape=$shape", shape > 0.3)
            assertTrue("$focal ${result.sourceDpi} ${result.textHeightPx}", result.sourceDpi > 900 && result.textHeightPx < 80)
            result.image.release()
        }
    }

    @Test
    fun aFailureAfterAStepReleasesTheReplacementToo() {
        val first = Mat(4, 4, CvType.CV_8UC3)
        val second = Mat(4, 4, CvType.CV_8UC3)
        val failed =
            runCatching {
                first.owned<Unit> {
                    it.swap(second)
                    error("fail")
                }
            }
        assertTrue(failed.isFailure)
        assertTrue(first.empty() && second.empty())
    }

    @Test
    fun theHintOutlineIsTestedLikeOpenCvDoes() {
        val corners = listOf(Point(10.0, 20.0), Point(200.0, 35.0), Point(180.0, 160.0), Point(25.0, 150.0))
        val polygon = MatOfPoint2f().apply { fromList(corners) }
        for (x in 0..220 step 5) {
            for (y in 0..180 step 5) {
                val wanted = Imgproc.pointPolygonTest(polygon, Point(x.toDouble(), y.toDouble()), false) >= 0
                assertEquals("$x $y", wanted, polygonHolds(corners, x.toDouble(), y.toDouble()))
            }
        }
        polygon.release()
    }

    @Test
    fun failedStepsReleaseTheImageTheyOwned() {
        val owned = Mat(4, 4, CvType.CV_8UC3)
        assertTrue(runCatching { owned.releaseOnFailure { error("fail") } }.isFailure)
        assertTrue(owned.empty())
        val twoChannels = Mat(40, 40, CvType.CV_8UC2)
        assertTrue(runCatching { trimToInk(twoChannels, 20.0) }.isFailure)
        assertTrue(twoChannels.empty())
    }
}
