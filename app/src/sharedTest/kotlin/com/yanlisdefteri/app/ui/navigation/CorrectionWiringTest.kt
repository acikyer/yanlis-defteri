package com.yanlisdefteri.app.ui.navigation

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import androidx.activity.ComponentActivity
import androidx.compose.material3.Text
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.yanlisdefteri.app.YanlisDefteriApplication
import com.yanlisdefteri.app.processing.ProcessingContainer
import com.yanlisdefteri.app.ui.theme.YanlisDefteriTheme
import com.yanlisdefteri.core.edit.EditRecipe
import com.yanlisdefteri.data.db.PhotoSource
import com.yanlisdefteri.data.db.QuestionEntity
import com.yanlisdefteri.data.files.StoreFolder
import com.yanlisdefteri.data.question.NewQuestion
import com.yanlisdefteri.data.question.QuestionImage
import com.yanlisdefteri.data.queue.NewPhoto
import com.yanlisdefteri.imaging.ImagingEngine
import com.yanlisdefteri.imaging.OpenCvImagingEngine
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.opencv.android.OpenCVLoader

private const val WAIT_MS = 30_000L
private const val HOME = "ana ekran"
private const val WIDTH = 900
private const val HEIGHT = 1200
private const val EDIT_IMAGE = "Görseli düzelt"
private const val DONE = "Tamam"

/** Cihazda Android kitaplığı, Robolectric'te masaüstü OpenCV yüklenir. */
private fun realImaging(): ImagingEngine =
    OpenCvImagingEngine {
        if (!OpenCVLoader.initLocal()) {
            Class.forName("nu.pattern.OpenCV").getMethod("loadLocally").invoke(null)
        }
    }

/** Gerçek depolar, görüntü motoru ve bağlantılar. */
@RunWith(AndroidJUnit4::class)
class CorrectionWiringTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private val application = ApplicationProvider.getApplicationContext<YanlisDefteriApplication>()
    private val data = application.container.data
    private val engine by lazy(::realImaging)
    private val dependencies by lazy {
        correctionDependencies(
            application.container,
            ProcessingContainer(application, data, { engine }, application.container.curriculum, false),
        ) { engine }
    }
    private lateinit var navController: NavHostController
    private lateinit var questionId: String

    @Before
    fun storeQuestion() =
        runBlocking {
            application.startup.join()
            val original = data.files.write(StoreFolder.ORIGINALS, "jpg") { page().compress(Bitmap.CompressFormat.JPEG, 95, it) }
            val photoId = data.photoQueue.enqueue(listOf(NewPhoto(original, PhotoSource.CAMERA))).single()
            check(data.photoQueue.claimNext()?.id == photoId)
            val image = data.files.write(StoreFolder.QUESTIONS, "png") { page().compress(Bitmap.CompressFormat.PNG, 100, it) }
            val thumb = data.files.write(StoreFolder.THUMBS, "jpg") { page().compress(Bitmap.CompressFormat.JPEG, 80, it) }
            val stored =
                QuestionImage(EditRecipe(), image, thumb, WIDTH, HEIGHT, 30.0, 200, false, false, byteArrayOf(1))
            // Robolectric BitmapFactory ilk kez arka planda kullanılırsa süreç düşüyor.
            BitmapFactory.decodeFile(data.files.file(original).path)
            questionId = data.photoQueue.complete(photoId, listOf(NewQuestion(stored, saved = true))).single()
        }

    @After
    fun removeQuestion() = runBlocking { data.questions.delete(listOf(questionId)) }

    private fun page(): Bitmap {
        val bitmap = Bitmap.createBitmap(WIDTH, HEIGHT, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        canvas.drawColor(Color.rgb(240, 240, 238))
        val paint =
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.BLACK
                textSize = 32f
            }
        repeat(6) { canvas.drawText("Bir torbada kırmızı ve mavi bilye vardır.", 60f, 200f + it * 70f, paint) }
        return bitmap
    }

    private fun question(): QuestionEntity = runBlocking { checkNotNull(data.questions.get(questionId)) }

    private fun waitFor(text: String) =
        compose.waitUntil(WAIT_MS) { compose.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty() }

    private fun openEditor() {
        compose.waitUntil(WAIT_MS) {
            compose.onAllNodesWithContentDescription(EDIT_IMAGE).fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithContentDescription(EDIT_IMAGE).performClick()
        waitFor(DONE)
        compose.onNodeWithText(DONE).assertIsEnabled()
    }

    private fun back() = compose.runOnUiThread { compose.activity.onBackPressedDispatcher.onBackPressed() }

    @Test
    fun cachesAreKeptOnCorrectionScreensAndReleasedOutsideThem() {
        var released = 0
        val counting =
            CorrectionDependencies(dependencies.edit, dependencies.tagging, dependencies.results, dependencies.sharer) {
                released++
            }
        compose.setContent {
            navController = rememberNavController()
            ReleaseCorrectionCaches(navController, counting)
            NavHost(navController, startDestination = HomeRoute) {
                composable<HomeRoute> { Text(HOME) }
                composable<ResultsRoute> {}
                composable<DuplicateRoute> {}
                composable<QuestionInfoRoute> {}
                composable<EditRoute> {}
                composable<CropRoute> {}
            }
        }
        compose.waitForIdle()
        val atHome = released
        val screens =
            listOf(ResultsRoute, DuplicateRoute("q"), QuestionInfoRoute("q"), EditRoute("q"), CropRoute("p"))

        screens.forEach { route ->
            compose.runOnUiThread { navController.navigate(route) }
            compose.waitForIdle()
        }
        assertEquals(atHome, released)

        compose.runOnUiThread { navController.popBackStack(HomeRoute, inclusive = false) }
        compose.waitForIdle()
        assertEquals(atHome + 1, released)
    }

    @Test
    fun questionInfoOpensTheEditorSavesTheNewImageAndReturns() {
        compose.setContent {
            YanlisDefteriTheme {
                navController = rememberNavController()
                ReleaseCorrectionCaches(navController, dependencies)
                NavHost(navController, startDestination = HomeRoute) {
                    composable<HomeRoute> { Text(HOME) }
                    correctionGraph(navController, dependencies)
                }
            }
        }
        compose.runOnUiThread { navController.navigate(QuestionInfoRoute(questionId)) }
        waitFor("Soru bilgisi")
        val before = question()

        openEditor()
        back()
        waitFor("Soru bilgisi")
        assertEquals(before.imageFile, question().imageFile)

        openEditor()
        compose.onNodeWithText("Döndür").performClick()
        compose.onNodeWithText(DONE).performClick()
        waitFor("Soru bilgisi")

        val after = question()
        assertEquals(1, after.recipe.quarterTurns)
        assertNotEquals(before.imageFile, after.imageFile)
        assertTrue(data.files.file(after.imageFile).length() > 0)
        back()
        waitFor(HOME)
    }
}
