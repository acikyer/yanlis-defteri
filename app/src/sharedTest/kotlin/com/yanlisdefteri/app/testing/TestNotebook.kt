package com.yanlisdefteri.app.testing

import android.content.Context
import android.content.ContextWrapper
import androidx.test.platform.app.InstrumentationRegistry
import com.yanlisdefteri.core.edit.EditRecipe
import com.yanlisdefteri.data.DataContainer
import com.yanlisdefteri.data.db.PhotoSource
import com.yanlisdefteri.data.files.StoreFolder
import com.yanlisdefteri.data.question.AiTags
import com.yanlisdefteri.data.question.NewQuestion
import com.yanlisdefteri.data.question.QuestionImage
import com.yanlisdefteri.data.queue.NewPhoto
import java.io.File

/** Her deftere ayrı klasör: aynı süreçte ikinci DataStore aynı dosyayı açamaz. */
private class IsolatedContext(
    base: Context,
    private val root: File,
) : ContextWrapper(base) {
    override fun getApplicationContext(): Context = this

    override fun getFilesDir(): File = File(root, "files").apply { mkdirs() }

    override fun getCacheDir(): File = File(root, "cache").apply { mkdirs() }

    override fun getDatabasePath(name: String): File = File(root, name)
}

/** Boş bir klasörde gerçek veri katmanı. */
class TestNotebook {
    val context: Context = IsolatedContext(InstrumentationRegistry.getInstrumentation().targetContext, testDirectory())
    val data = DataContainer.create(context, testClock)

    /** Gerçek kuyruktan geçirip deftere kaydeder; soru kimliklerini sırayla döner. */
    suspend fun save(
        images: List<SyntheticQuestion>,
        tags: AiTags = AiTags(),
        saved: Boolean = true,
    ): List<String> {
        val original = data.files.write(StoreFolder.ORIGINALS, "jpg") { it.write(1) }
        data.photoQueue.enqueue(listOf(NewPhoto(original, PhotoSource.CAMERA)))
        val photo = checkNotNull(data.photoQueue.claimNext())
        return data.photoQueue.complete(photo.id, images.map { NewQuestion(store(it), tags, saved = saved) })
    }

    private fun store(question: SyntheticQuestion): QuestionImage {
        val path =
            data.files.write(StoreFolder.QUESTIONS, "png") { output ->
                syntheticImage(question.text, question.width, question.height).inputStream().use { it.copyTo(output) }
            }
        return QuestionImage(
            recipe = EditRecipe(),
            imageFile = path,
            thumbFile = data.files.write(StoreFolder.THUMBS, "png") { it.write(1) },
            widthPx = question.width,
            heightPx = question.height,
            textHeightPx = question.textHeightPx,
            sourceDpi = 300,
            hasColor = true,
            lowQuality = false,
            contentHash = question.text.toByteArray(),
        )
    }
}

class SyntheticQuestion(
    val text: String,
    val width: Int = 900,
    val height: Int = 600,
    val textHeightPx: Double = 30.0,
)
