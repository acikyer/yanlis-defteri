package com.yanlisdefteri.app.ui.edit

import com.yanlisdefteri.core.edit.EditRecipe
import com.yanlisdefteri.data.db.QuestionEntity
import com.yanlisdefteri.data.db.QuestionStatus
import com.yanlisdefteri.data.db.TagState
import com.yanlisdefteri.data.files.FileStore
import com.yanlisdefteri.data.question.QuestionRepository
import com.yanlisdefteri.imaging.ImagingEngine
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.util.concurrent.ConcurrentHashMap

@Suppress("LongParameterList")
class DataEditGateway(
    private val questions: QuestionRepository,
    private val files: FileStore,
    private val imaging: ImagingEngine,
    private val photos: PhotoLookup,
    opener: PhotoOpener,
    writer: QuestionImageWriter,
    requeue: PhotoRequeue,
    private val dispatcher: CoroutineDispatcher = Dispatchers.Default,
) : EditGateway {
    private val mutex = Mutex()
    private val cache = PreviewCache(opener)
    private val automatic = ConcurrentHashMap<String, EditRecipe>()
    private val rewriter = QuestionRewriter(questions, files, imaging, opener, writer)
    private val splitter = PhotoSplitter(questions, requeue, rewriter)

    override suspend fun load(questionId: String): EditSource? {
        val question = questions.get(questionId) ?: return null
        val recipe = question.recipe
        if (!recipe.isOriginal() && !recipe.cropExact) automatic.putIfAbsent(questionId, recipe)
        val remembered = automatic[questionId] ?: EditRecipe(quarterTurns = recipe.quarterTurns)
        return EditSource(
            photoId = question.photoId,
            settings = settingsOf(recipe),
            automaticSettings = settingsOf(remembered),
            aiAdjusted = question.tagState == TagState.DONE && !recipe.cropExact,
        )
    }

    override suspend fun preview(
        questionId: String,
        settings: EditSettings,
    ): EditPreview =
        locked {
            val question = existing(questionId)
            val recipe = recipeOf(question, settings)
            val photo = cache.photo(originalPath(question.photoId))
            val key = recipe.asOriginal()
            val before =
                cache.before(key) { imaging.render(photo, key, question.sourceDpi).use { it.image.toImageBitmap() } }
            val after = imaging.render(photo, recipe, question.sourceDpi).use { it.image.toImageBitmap() }
            EditPreview(before, after, question.sourceDpi)
        }

    override suspend fun apply(
        questionId: String,
        settings: EditSettings,
    ) = locked {
        withContext(NonCancellable) {
            val question = existing(questionId)
            val recipe = recipeOf(question, settings)
            if (recipe != question.recipe) {
                rewriter.withFullPhoto(originalPath(question.photoId)) { rewriter.replace(question, it, recipe) }
            }
        }
    }

    override suspend fun loadPhoto(photoId: String): CropSource? =
        locked {
            val file = photos.originalFile(photoId) ?: return@locked null
            val photo = cache.photo(files.file(file).absolutePath)
            val found = questions.ofPhoto(photoId)
            val turns = found.firstOrNull()?.recipe?.quarterTurns ?: imaging.detectQuarterTurns(photo)
            splitter.opened(photoId, turns, found)
            val frames =
                if (found.isEmpty()) {
                    imaging.proposeRegions(photo, turns).map { CropFrame(null, it.toCropBox()) }
                } else {
                    found.map {
                        CropFrame(
                            it.id,
                            it.recipe
                                .turnedTo(turns)
                                .area()
                                .toCropBox(),
                        )
                    }
                }
            CropSource(photo.uprightBitmap(turns), frames)
        }

    override suspend fun split(
        photoId: String,
        frames: List<CropFrame>,
    ) = locked {
        // Yarıda iptal, soruların bir kısmını eski çerçevede bırakmasın.
        withContext(NonCancellable) {
            splitter.split(photoId, originalPath(photoId), questions.ofPhoto(photoId), frames)
        }
    }

    /** Önbellekteki küçük görüntüyü bırakır. */
    suspend fun close() = mutex.withLock { cache.clear() }

    private fun recipeOf(
        question: QuestionEntity,
        settings: EditSettings,
    ): EditRecipe {
        val stored = question.recipe
        val tones =
            if (stored.isOriginal()) {
                // Otomatik düzeltme geri getirilirken onun kontrast ve renk seçimi de döner.
                automatic[question.id]?.takeIf { settingsOf(it) == settings } ?: EditRecipe()
            } else {
                stored
            }
        return recipeFor(stored, tones, settings)
    }

    private suspend fun existing(questionId: String): QuestionEntity = checkNotNull(questions.get(questionId)) { "Soru silinmiş" }

    private suspend fun originalPath(photoId: String): String {
        val file = checkNotNull(photos.originalFile(photoId)) { "Fotoğraf silinmiş" }
        return files.file(file).absolutePath
    }

    private suspend fun <T> locked(block: suspend CoroutineScope.() -> T): T = mutex.withLock { withContext(dispatcher, block) }
}

private suspend fun QuestionRepository.ofPhoto(photoId: String): List<QuestionEntity> =
    QuestionStatus.entries
        .flatMap { status -> observeByStatus(status).first().asReversed() }
        .filter { it.photoId == photoId }
        .sortedBy { it.createdAt }
