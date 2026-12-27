package com.yanlisdefteri.app.e2e.correction

import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.net.Uri
import androidx.activity.ComponentActivity
import androidx.activity.compose.LocalActivityResultRegistryOwner
import androidx.activity.compose.setContent
import androidx.activity.result.ActivityResultRegistry
import androidx.activity.result.ActivityResultRegistryOwner
import androidx.activity.result.contract.ActivityResultContract
import androidx.compose.material3.Text
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.AndroidComposeTestRule
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.core.app.ActivityOptionsCompat
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.rules.ActivityScenarioRule
import com.yanlisdefteri.app.YanlisDefteriApplication
import com.yanlisdefteri.app.processing.ProcessingContainer
import com.yanlisdefteri.app.share.QuestionImageSharer
import com.yanlisdefteri.app.ui.navigation.CAPTURED_PHOTO_PATH
import com.yanlisdefteri.app.ui.navigation.CameraRoute
import com.yanlisdefteri.app.ui.navigation.CorrectionDependencies
import com.yanlisdefteri.app.ui.navigation.HomeRoute
import com.yanlisdefteri.app.ui.navigation.QuestionInfoRoute
import com.yanlisdefteri.app.ui.navigation.correctionDependencies
import com.yanlisdefteri.app.ui.navigation.correctionGraph
import com.yanlisdefteri.app.ui.theme.YanlisDefteriTheme
import com.yanlisdefteri.core.edit.EditRecipe
import com.yanlisdefteri.data.db.BookEntity
import com.yanlisdefteri.data.db.PhotoSource
import com.yanlisdefteri.data.db.QuestionEntity
import com.yanlisdefteri.data.files.StoreFolder
import com.yanlisdefteri.data.question.NewQuestion
import com.yanlisdefteri.data.question.QuestionImage
import com.yanlisdefteri.data.queue.NewPhoto
import com.yanlisdefteri.imaging.ImagingEngine
import com.yanlisdefteri.imaging.OpenCvImagingEngine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.opencv.android.OpenCVLoader
import java.io.File

internal const val HOME = "ana ekran"
internal const val CAMERA = "kamera ekranı"
private const val WAIT_MS = 30_000L
private const val WIDTH = 900
private const val HEIGHT = 1200

internal typealias ComposeActivityRule =
    AndroidComposeTestRule<ActivityScenarioRule<ComponentActivity>, ComponentActivity>

/** Cihazda Android kitaplığı, Robolectric'te masaüstü OpenCV yüklenir. */
private fun realImaging(): ImagingEngine =
    OpenCvImagingEngine {
        if (!OpenCVLoader.initLocal()) {
            Class.forName("nu.pattern.OpenCV").getMethod("loadLocally").invoke(null)
        }
    }

/** Gerçek Room, dosya deposu ve gezinme; yalnız sistem pencereleri ile kamera taklit edilir. */
@Suppress("TooManyFunctions") // Testlerin ortak kullanım yüzeyi; her biri tek adımdır.
internal class InfoDataHarness(
    private val compose: ComposeActivityRule,
) {
    val application = ApplicationProvider.getApplicationContext<YanlisDefteriApplication>()
    val data = application.container.data
    lateinit var navController: NavHostController
    val started = mutableListOf<Intent>()
    val picks = mutableListOf<Pair<ActivityResultContract<*, *>, Any?>>()
    var cameraRoute: CameraRoute? = null
    var galleryUri: Uri? = null
    private val questionIds = mutableListOf<String>()

    private val recordingContext =
        object : ContextWrapper(application) {
            override fun getApplicationContext(): Context = application

            override fun startActivity(intent: Intent) {
                started += intent
            }
        }

    private val registry =
        object : ActivityResultRegistry() {
            override fun <I, O> onLaunch(
                requestCode: Int,
                contract: ActivityResultContract<I, O>,
                input: I,
                options: ActivityOptionsCompat?,
            ) {
                picks += contract to input
                dispatchResult(requestCode, galleryUri)
            }
        }

    private fun dependencies(): CorrectionDependencies {
        val engine = lazy(::realImaging)
        val processing =
            ProcessingContainer(application, data, { engine.value }, application.container.curriculum, false)
        val real = correctionDependencies(application.container, processing) { engine.value }
        val sharer = QuestionImageSharer(recordingContext)
        return CorrectionDependencies(real.edit, real.tagging, real.results, sharer, real.releaseCaches)
    }

    fun storeQuestion(saved: Boolean = true): String =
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
            val id = data.photoQueue.complete(photoId, listOf(NewQuestion(stored, saved = saved))).single()
            questionIds += id
            id
        }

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

    fun cleanUp() =
        runBlocking {
            data.questions.delete(questionIds)
            books().forEach { data.books.delete(it.id) }
        }

    fun question(id: String): QuestionEntity? = runBlocking { data.questions.get(id) }

    fun books(): List<BookEntity> = runBlocking { data.books.observe().first() }

    fun file(path: String): File = data.files.file(path)

    fun launch() {
        val dependencies = dependencies()
        val owner =
            object : ActivityResultRegistryOwner {
                override val activityResultRegistry = registry
            }
        val activity = compose.activity
        compose.runOnUiThread {
            activity.setContent {
                YanlisDefteriTheme {
                    CompositionLocalProvider(LocalActivityResultRegistryOwner provides owner) {
                        navController = rememberNavController()
                        NavHost(navController, startDestination = HomeRoute) {
                            composable<HomeRoute> { Text(HOME) }
                            composable<CameraRoute> {
                                cameraRoute = it.toRoute<CameraRoute>()
                                Text(CAMERA)
                            }
                            correctionGraph(navController, dependencies)
                        }
                    }
                }
            }
        }
        compose.waitForIdle()
    }

    /** Uygulama kapanıp açılmış gibi: etkinlik, gezinme, ViewModel ve geçitler yeniden kurulur. */
    fun relaunch() {
        compose.activityRule.scenario.recreate()
        launch()
    }

    fun open(id: String) {
        compose.runOnUiThread { navController.navigate(QuestionInfoRoute(id)) }
        waitFor("Soru bilgisi")
        // Başlık yüklenmeden de görünür; alanlar gelince "Kaydet" çıkar.
        waitFor("Kaydet")
    }

    fun waitFor(text: String) = compose.waitUntil(WAIT_MS) { present(text) }

    // Robolectric'te compose.waitUntil ana kuyruğu işletmez; yalnız veriye bakan koşul arka plan işinin dönüşünü bekletir.
    fun waitUntil(condition: () -> Boolean) =
        compose.waitUntil(WAIT_MS) {
            compose.waitForIdle()
            condition()
        }

    fun present(text: String): Boolean = compose.onAllNodes(hasText(text)).fetchSemanticsNodes().isNotEmpty()

    fun tap(text: String) {
        waitFor(text)
        compose.onNode(hasText(text)).performClick()
        compose.waitForIdle()
    }

    fun scrollAndTap(text: String) {
        waitFor(text)
        compose.onNode(hasText(text)).performScrollTo().performClick()
        compose.waitForIdle()
    }

    fun tapDescribed(description: String) {
        compose.waitUntil(WAIT_MS) {
            compose.onAllNodes(hasContentDescription(description)).fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNode(hasContentDescription(description)).performClick()
        compose.waitForIdle()
    }

    fun back() {
        compose.runOnUiThread { compose.activity.onBackPressedDispatcher.onBackPressed() }
        compose.waitForIdle()
    }

    /** Kamera ekranının yaptığı: yolu önceki ekrana yazıp kendini kapatır. */
    fun cameraReturns(path: String) {
        compose.runOnUiThread {
            navController.previousBackStackEntry?.savedStateHandle?.set(CAPTURED_PHOTO_PATH, path)
            navController.popBackStack<CameraRoute>(inclusive = true)
        }
        compose.waitForIdle()
    }
}
