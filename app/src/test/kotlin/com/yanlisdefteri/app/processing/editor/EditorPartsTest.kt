package com.yanlisdefteri.app.processing.editor

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import androidx.exifinterface.media.ExifInterface
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.yanlisdefteri.app.processing.Harness
import com.yanlisdefteri.app.processing.VisionOutcome
import com.yanlisdefteri.core.edit.EditRecipe
import com.yanlisdefteri.core.edit.NormRect
import com.yanlisdefteri.core.edit.QualityIssue
import com.yanlisdefteri.core.edit.QualityVerdict
import com.yanlisdefteri.core.model.RetakeReason
import com.yanlisdefteri.data.files.FileStore
import com.yanlisdefteri.data.files.InsufficientSpaceException
import com.yanlisdefteri.imaging.ImagingEngine
import com.yanlisdefteri.imaging.PhotoInput
import com.yanlisdefteri.imaging.PhotoQuality
import com.yanlisdefteri.imaging.ProcessedImage
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.opencv.core.Mat
import java.io.File
import java.io.IOException

/** Dosya yazımı motoru çağırmaz. */
private object NoEngine : ImagingEngine {
    override fun measure(photo: PhotoInput): PhotoQuality = error("çağrılmaz")

    override fun detectQuarterTurns(photo: PhotoInput): Int = error("çağrılmaz")

    override fun proposeRegions(
        photo: PhotoInput,
        quarterTurns: Int,
    ): List<NormRect> = error("çağrılmaz")

    override fun snapCrop(
        photo: PhotoInput,
        quarterTurns: Int,
        approx: NormRect,
    ): NormRect = error("çağrılmaz")

    override fun process(
        photo: PhotoInput,
        recipe: EditRecipe,
    ): ProcessedImage = error("çağrılmaz")

    override fun contentHash(image: Mat): ByteArray = error("çağrılmaz")

    override fun similarity(
        a: ByteArray,
        b: ByteArray,
    ): Double = error("çağrılmaz")
}

@RunWith(AndroidJUnit4::class)
class EditorPartsTest {
    @get:Rule
    val folder = TemporaryFolder()

    private fun quality(
        verdict: QualityVerdict,
        vararg issues: QualityIssue,
    ) = PhotoQuality(verdict, issues.toSet(), 0.0, 0.0, null, 0)

    /** Köşeleri kırmızı, yeşil / mavi, sarı olan yatay fotoğraf. */
    private fun photo(orientation: Int): File {
        val bitmap = Bitmap.createBitmap(80, 40, Bitmap.Config.ARGB_8888)
        val colors = listOf(Color.RED, Color.GREEN, Color.BLUE, Color.YELLOW)
        for (x in 0 until 80) {
            for (y in 0 until 40) {
                bitmap.setPixel(x, y, colors[x / 40 + 2 * (y / 20)])
            }
        }
        val file = folder.newFile("p$orientation.jpg")
        file.outputStream().use { bitmap.compress(Bitmap.CompressFormat.JPEG, 100, it) }
        ExifInterface(file).apply {
            setAttribute(ExifInterface.TAG_ORIENTATION, orientation.toString())
            setAttribute(ExifInterface.TAG_FOCAL_LENGTH_IN_35MM_FILM, "26")
            saveAttributes()
        }
        return file
    }

    /** Sol üst, sağ üst, sol alt, sağ alt: R, G, B, Y. */
    private fun cornerColors(bitmap: Bitmap): String =
        listOf(1 to 1, 3 to 1, 1 to 3, 3 to 3)
            .map { (x, y) ->
                val pixel = bitmap.getPixel(bitmap.width * x / 4, bitmap.height * y / 4)
                val red = Color.red(pixel) > 128
                val green = Color.green(pixel) > 128
                if (red && green) {
                    'Y'
                } else if (red) {
                    'R'
                } else if (green) {
                    'G'
                } else {
                    'B'
                }
            }.joinToString("")

    @Test
    fun exifRotationAndMirrorAreApplied() {
        val expected =
            mapOf(
                ExifInterface.ORIENTATION_NORMAL to (80 to "RGBY"),
                ExifInterface.ORIENTATION_FLIP_HORIZONTAL to (80 to "GRYB"),
                ExifInterface.ORIENTATION_ROTATE_180 to (80 to "YBGR"),
                ExifInterface.ORIENTATION_FLIP_VERTICAL to (80 to "BYRG"),
                ExifInterface.ORIENTATION_TRANSPOSE to (40 to "RBGY"),
                ExifInterface.ORIENTATION_ROTATE_90 to (40 to "BRYG"),
                ExifInterface.ORIENTATION_TRANSVERSE to (40 to "YGBR"),
                ExifInterface.ORIENTATION_ROTATE_270 to (40 to "GYRB"),
            )
        expected.forEach { (orientation, result) ->
            val decoded = decodePhoto(photo(orientation))

            assertEquals("$orientation", result.first, decoded.bitmap.width)
            assertEquals("$orientation", result.second, cornerColors(decoded.bitmap))
            assertEquals(26.0, decoded.focal35mm)
        }
    }

    @Test
    fun transparentPixelsBecomeWhite() {
        val bitmap = Bitmap.createBitmap(10, 10, Bitmap.Config.ARGB_8888)
        bitmap.setPixel(0, 0, Color.BLACK)
        val file = folder.newFile("saydam.png")
        file.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }

        val decoded = decodePhoto(file).bitmap

        assertEquals(Color.BLACK, decoded.getPixel(0, 0))
        assertEquals(Color.WHITE, decoded.getPixel(5, 5))
    }

    @Test
    fun missingFocalIsNullAndUnreadableFileThrows() {
        val bitmap = Bitmap.createBitmap(10, 10, Bitmap.Config.ARGB_8888)
        val plain = folder.newFile("plain.png")
        plain.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }

        assertNull(decodePhoto(plain).focal35mm)
        assertThrows(IOException::class.java) { decodePhoto(folder.newFile("bos.jpg")) }
    }

    @Test
    fun photosAboveTwentyMegapixelsAreSampledDown() {
        assertEquals(1, sampleSizeFor(5000, 4000))
        assertEquals(2, sampleSizeFor(5001, 4000))
        assertEquals(4, sampleSizeFor(12_000, 9000))
    }

    @Test
    fun retakeReasonFollowsPriority() {
        val all = QualityIssue.entries.toTypedArray()
        assertEquals(RetakeReason.Blurry, retakeReasonOf(quality(QualityVerdict.RETAKE, *all)))
        val order =
            listOf(
                QualityIssue.BLURRY to RetakeReason.Blurry,
                QualityIssue.GLARE to RetakeReason.Glare,
                QualityIssue.LOW_RESOLUTION to RetakeReason.LowResolution,
                QualityIssue.TOO_SMALL to RetakeReason.LowResolution,
                QualityIssue.NO_TEXT to RetakeReason.NoQuestion,
                QualityIssue.DARK to RetakeReason.Unclear,
            )
        order.forEachIndexed { index, (_, reason) ->
            val rest = order.drop(index).map { it.first }.toTypedArray()
            assertEquals(reason, retakeReasonOf(quality(QualityVerdict.RETAKE, *rest)))
        }
        assertEquals(RetakeReason.Unclear, retakeReasonOf(quality(QualityVerdict.RETAKE)))
        assertNull(retakeReasonOf(quality(QualityVerdict.SOFT, QualityIssue.BLURRY)))
    }

    private fun encoded() =
        EncodedQuestion(
            byteArrayOf(1),
            "png",
            byteArrayOf(2),
            byteArrayOf(3),
            ImageMeasures(10, 20, 30.0, 200, hasColor = false, lowQuality = true),
        )

    @Test
    fun writerStoresImageAndThumbnail() {
        val files = FileStore(folder.newFolder("a"), folder.newFolder("ac"))

        val image = QuestionImageWriter(NoEngine, files).store(encoded(), EditRecipe(quarterTurns = 1))

        assertTrue(image.imageFile.startsWith("questions/") && image.imageFile.endsWith(".png"))
        assertTrue(image.thumbFile.startsWith("thumbs/") && image.thumbFile.endsWith(".jpg"))
        assertEquals(
            2,
            files
                .file(image.thumbFile)
                .readBytes()
                .single()
                .toInt(),
        )
        assertTrue(image.lowQuality)
        assertEquals(1, image.recipe.quarterTurns)
    }

    @Test
    fun failedThumbnailDeletesTheImage() {
        val root = folder.newFolder("b")
        var writes = 0
        val files = FileStore(root, folder.newFolder("bc")) { if (writes++ == 0) Long.MAX_VALUE else 0 }

        assertThrows(InsufficientSpaceException::class.java) {
            QuestionImageWriter(NoEngine, files).store(encoded(), EditRecipe())
        }

        assertTrue(File(root, "questions").list().orEmpty().isEmpty())
    }

    @Test
    fun questionImageIsSentAsJpegWithBoundedLongSide() =
        runBlocking<Unit> {
            val harness = Harness()
            harness.vision.fallback = VisionOutcome.NotConfigured
            harness.add()
            harness.run()
            val question = harness.questions().single()
            val files = harness.data.files
            val bitmap = Bitmap.createBitmap(3200, 800, Bitmap.Config.ARGB_8888)
            files.file(question.imageFile).outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
            val reader = QuestionJpegReader(files)

            val jpeg = checkNotNull(reader.read(question))

            val sent = BitmapFactory.decodeByteArray(jpeg, 0, jpeg.size)
            assertEquals(1600 to 400, sent.width to sent.height)
            assertEquals(0xFF.toByte(), jpeg[0])
            files.delete(listOf(question.imageFile))
            assertNull(reader.read(question))
        }
}
