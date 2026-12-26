package com.yanlisdefteri.app.ui.edit

import android.content.Context
import android.content.SharedPreferences
import androidx.test.core.app.ApplicationProvider
import com.yanlisdefteri.core.edit.EditRecipe
import com.yanlisdefteri.core.edit.NormRect
import com.yanlisdefteri.data.DataContainer
import com.yanlisdefteri.data.db.PhotoSource
import com.yanlisdefteri.data.db.QuestionEntity
import com.yanlisdefteri.data.db.TagState
import com.yanlisdefteri.data.files.StoreFolder
import com.yanlisdefteri.data.question.NewQuestion
import com.yanlisdefteri.data.question.QuestionImage
import com.yanlisdefteri.data.question.QuestionRepository
import com.yanlisdefteri.data.queue.NewPhoto
import com.yanlisdefteri.imaging.ImagingEngine
import com.yanlisdefteri.imaging.OpenCvImagingEngine
import com.yanlisdefteri.imaging.PhotoInput
import com.yanlisdefteri.imaging.ProcessedImage
import com.yanlisdefteri.imaging.ops.resized
import nu.pattern.OpenCV
import org.opencv.core.CvType
import org.opencv.core.Mat
import org.opencv.core.MatOfByte
import org.opencv.core.Point
import org.opencv.core.Scalar
import org.opencv.imgcodecs.Imgcodecs
import org.opencv.imgproc.Imgproc
import java.io.File
import java.time.Clock

internal const val PHOTO_WIDTH = 900
internal const val PHOTO_HEIGHT = 1200
private const val ROWS_PER_QUESTION = 4

/** Kodla çizilen, iki sorulu sayfa. */
private fun syntheticPage(): ByteArray {
    val page = Mat(PHOTO_HEIGHT, PHOTO_WIDTH, CvType.CV_8UC3, Scalar(235.0, 235.0, 235.0))
    for (top in listOf(140, 700)) {
        repeat(ROWS_PER_QUESTION) { row ->
            val at = Point(80.0, top + row * 60.0)
            val line = "Bir torbada kirmizi bilye vardir $row"
            Imgproc.putText(page, line, at, Imgproc.FONT_HERSHEY_SIMPLEX, 1.0, Scalar(20.0, 20.0, 20.0), 2)
        }
    }
    val bytes = MatOfByte()
    Imgcodecs.imencode(".png", page, bytes)
    return bytes.toArray().also {
        page.release()
        bytes.release()
    }
}

/** Gerçek depolar ve gerçek OpenCV; yalnız başka işlerden gelecek parçalar sahte. */
internal class GatewayFixture {
    val data = DataContainer.create(ApplicationProvider.getApplicationContext(), Clock.systemUTC())
    private val imaging = OpenCvImagingEngine { OpenCV.loadLocally() }
    private val originals = mutableMapOf<String, String>()

    var failWrite = 0
    var deleteBeforeReplace: String? = null
    var reprocessAnswer = true
    var failAddRegions = false
    var failDelete = false
    var detectedTurns: Int? = null
    var fullOpens = 0
    var smallOpens = 0
    val opened = mutableListOf<Mat>()
    val written = mutableListOf<QuestionImage>()
    val reprocessed = mutableListOf<List<NormRect>>()
    val added = mutableListOf<List<NormRect>>()
    val sentTurns = mutableListOf<Int>()

    private val requeue =
        object : PhotoRequeue {
            override suspend fun reprocess(
                photoId: String,
                regions: List<NormRect>,
                turns: Int,
            ): Boolean {
                sentTurns += turns
                reprocessed += regions
                return reprocessAnswer
            }

            override suspend fun addRegions(
                photoId: String,
                regions: List<NormRect>,
                turns: Int,
            ) {
                check(!failAddRegions) { "eklenemedi" }
                sentTurns += turns
                added += regions
            }
        }

    private val questions =
        object : QuestionRepository by data.questions {
            override suspend fun delete(questionIds: List<String>) {
                check(!failDelete) { "silinemedi" }
                data.questions.delete(questionIds)
            }
        }

    val engine: ImagingEngine =
        object : ImagingEngine by imaging {
            override fun detectQuarterTurns(photo: PhotoInput): Int = detectedTurns ?: imaging.detectQuarterTurns(photo)
        }

    val preferences: SharedPreferences =
        ApplicationProvider.getApplicationContext<Context>().getSharedPreferences("automatic", Context.MODE_PRIVATE)

    val gateway = newGateway()

    /** Aynı kalıcı verilerle yeni örnek: uygulamanın yeniden açılması. */
    fun newGateway() =
        DataEditGateway(
            questions = questions,
            files = data.files,
            imaging = engine,
            photos = { originals[it] },
            opener = { path, maxEdge -> open(path, maxEdge) },
            writer = { image, recipe -> write(image, recipe) },
            requeue = requeue,
            automatic = PreferencesAutomaticRecipes(preferences),
        )

    private fun open(
        path: String,
        maxEdge: Int?,
    ): PhotoInput {
        if (maxEdge == null) fullOpens++ else smallOpens++
        var image = Imgcodecs.imdecode(MatOfByte(*File(path).readBytes()), Imgcodecs.IMREAD_COLOR)
        val scale = maxEdge?.let { it.toDouble() / maxOf(image.cols(), image.rows()) } ?: 1.0
        if (scale < 1) image = resized(image, scale).also { image.release() }
        opened += image
        return PhotoInput(image, null)
    }

    private suspend fun write(
        image: ProcessedImage,
        recipe: EditRecipe,
    ): QuestionImage {
        check(failWrite == 0 || written.size + 1 != failWrite) { "yazılamadı" }
        deleteBeforeReplace?.let { data.questions.delete(listOf(it)) }
        val bytes = MatOfByte()
        Imgcodecs.imencode(".png", image.image, bytes)
        val encoded = bytes.toArray()
        return QuestionImage(
            recipe = recipe,
            imageFile = data.files.write(StoreFolder.QUESTIONS, "png") { it.write(encoded) },
            thumbFile = data.files.write(StoreFolder.THUMBS, "png") { it.write(encoded) },
            widthPx = image.image.cols(),
            heightPx = image.image.rows(),
            textHeightPx = image.textHeightPx,
            sourceDpi = image.sourceDpi,
            hasColor = image.hasColor,
            lowQuality = false,
            contentHash = imaging.contentHash(image.image),
        ).also { written += it }
    }

    suspend fun addPhoto(vararg recipes: EditRecipe): Pair<String, List<String>> {
        val bytes = syntheticPage()
        val original = data.files.write(StoreFolder.ORIGINALS, "png") { it.write(bytes) }
        val photoId = data.photoQueue.enqueue(listOf(NewPhoto(original, PhotoSource.CAMERA))).single()
        originals[photoId] = original
        check(data.photoQueue.claimNext()?.id == photoId)
        if (recipes.isEmpty()) return photoId to emptyList()
        return photoId to data.photoQueue.complete(photoId, recipes.map { newQuestion(it) })
    }

    suspend fun newQuestion(recipe: EditRecipe): NewQuestion {
        val file = data.files.write(StoreFolder.QUESTIONS, "png") { out -> out.write(1) }
        val thumb = data.files.write(StoreFolder.THUMBS, "png") { out -> out.write(1) }
        val image = QuestionImage(recipe, file, thumb, 100, 50, 30.0, 320, false, false, byteArrayOf(1))
        return NewQuestion(image, tagState = TagState.DONE)
    }

    suspend fun question(id: String): QuestionEntity = checkNotNull(data.questions.get(id))

    fun exists(path: String) = data.files.file(path).exists()
}
