package com.yanlisdefteri.app.e2e.correction

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.net.Uri
import androidx.activity.ComponentActivity
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.yanlisdefteri.app.testing.Covers
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import kotlin.math.abs

private const val COLOR_TOLERANCE = 12

@Suppress("TooManyFunctions") // Her test bir çözüm düğmesidir.
@RunWith(AndroidJUnit4::class)
class InfoSolutionTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private val harness by lazy { InfoDataHarness(compose) }
    private lateinit var questionId: String

    @Before
    fun openQuestion() {
        questionId = harness.storeQuestion()
        harness.launch()
        harness.open(questionId)
    }

    @After
    fun cleanUp() = harness.cleanUp()

    private fun photo(
        name: String,
        color: Int,
    ): File {
        val bitmap = Bitmap.createBitmap(400, 300, Bitmap.Config.ARGB_8888)
        Canvas(bitmap).drawColor(color)
        val file = File(harness.application.cacheDir, "$name.jpg")
        file.outputStream().use { bitmap.compress(Bitmap.CompressFormat.JPEG, 95, it) }
        // Robolectric BitmapFactory ilk kez arka planda kullanılırsa süreç düşüyor.
        BitmapFactory.decodeFile(file.path)
        return file
    }

    private fun solution(): File? = harness.question(questionId)?.solutionFile?.let(harness::file)

    private fun assertColor(
        expected: Int,
        file: File?,
    ) {
        val bitmap = BitmapFactory.decodeFile(checkNotNull(file).path)
        val actual = bitmap.getPixel(bitmap.width / 2, bitmap.height / 2)
        val channels = listOf<(Int) -> Int>(Color::red, Color::green, Color::blue)
        assertTrue(channels.all { abs(it(expected) - it(actual)) <= COLOR_TOLERANCE })
    }

    private fun takePhoto(file: File) {
        harness.tap("Fotoğraf çek")
        harness.waitFor(CAMERA)
        assertEquals(true, harness.cameraRoute?.singleShot)
        harness.cameraReturns(file.path)
    }

    private fun pickPhoto(file: File) {
        harness.galleryUri = Uri.fromFile(file)
        harness.tap("Galeriden seç")
    }

    private fun waitForViewerImage() =
        harness.waitUntil {
            compose.onAllNodes(hasContentDescription("Çözüm fotoğrafı")).fetchSemanticsNodes().isNotEmpty()
        }

    @Test
    @Covers("SOR-12", "SOR-15", "SOR-17")
    fun cameraPhotoIsStoredBehindTheQuestionAndCanBeOpened() {
        val shot = photo("cekim", Color.RED)

        harness.scrollAndTap("Çözümü ekle")
        takePhoto(shot)
        harness.waitFor("Çözümü gör")

        assertColor(Color.RED, solution())
        assertFalse(shot.exists())

        harness.relaunch()
        harness.open(questionId)
        harness.scrollAndTap("Çözümü gör")
        waitForViewerImage()
    }

    @Test
    @Covers("SOR-16")
    fun galleryPhotoIsAttachedThroughThePhotoPicker() {
        harness.scrollAndTap("Çözümü ekle")
        pickPhoto(photo("galeri", Color.BLUE))
        harness.waitFor("Çözümü gör")

        val (contract, input) = harness.picks.single()
        assertTrue(contract is ActivityResultContracts.PickVisualMedia)
        assertEquals(ActivityResultContracts.PickVisualMedia.ImageOnly, (input as PickVisualMediaRequest).mediaType)
        assertColor(Color.BLUE, solution())
    }

    @Test
    @Covers("SOR-16", "SOR-21")
    fun closingThePickerOrTheSourceDialogAttachesNothing() {
        harness.scrollAndTap("Çözümü ekle")
        harness.tap("Vazgeç")
        assertFalse(harness.present("Galeriden seç"))
        harness.scrollAndTap("Çözümü ekle")
        harness.tap("Galeriden seç")

        assertEquals(1, harness.picks.size)
        harness.waitFor("Çözümü ekle")
        assertNull(solution())
    }

    @Test
    @Covers("SOR-18")
    fun newSolutionReplacesTheOldOne() {
        harness.scrollAndTap("Çözümü ekle")
        takePhoto(photo("ilk", Color.RED))
        harness.waitFor("Çözümü gör")
        val old = checkNotNull(solution())

        harness.scrollAndTap("Çözümü gör")
        harness.tap("Çözümü değiştir")
        pickPhoto(photo("yeni", Color.GREEN))
        harness.waitUntil { solution() != old }
        harness.waitFor("Çözümü gör")

        assertNotEquals(old, solution())
        assertColor(Color.GREEN, solution())
        assertFalse(old.exists())
    }

    @Test
    @Covers("SOR-19", "SOR-20", "SOR-21")
    fun removingTheSolutionAsksAndKeepsTheQuestion() {
        harness.scrollAndTap("Çözümü ekle")
        takePhoto(photo("silinecek", Color.RED))
        harness.waitFor("Çözümü gör")
        val stored = checkNotNull(solution())

        harness.scrollAndTap("Çözümü gör")
        harness.tap("Çözümü sil")
        harness.tap("Vazgeç")
        assertTrue(stored.exists())
        harness.tap("Çözümü sil")
        harness.tap("Sil")
        harness.waitFor("Çözümü ekle")

        assertNull(solution())
        assertFalse(stored.exists())
        assertTrue(harness.file(checkNotNull(harness.question(questionId)).imageFile).exists())
    }

    @Test
    @Covers("SOR-23")
    fun rejectedSolutionIsAddedAgainWithRetry() {
        val broken = File(harness.application.cacheDir, "bozuk.jpg").apply { writeText("görsel değil") }
        harness.scrollAndTap("Çözümü ekle")
        pickPhoto(broken)
        harness.waitFor("Yeniden dene")
        assertNull(solution())

        photo("bozuk", Color.BLUE)
        harness.tap("Yeniden dene")
        harness.waitFor("Çözümü gör")

        assertColor(Color.BLUE, solution())
        assertEquals(1, harness.picks.size)
        assertFalse(harness.present("Yeniden dene"))
    }
}
