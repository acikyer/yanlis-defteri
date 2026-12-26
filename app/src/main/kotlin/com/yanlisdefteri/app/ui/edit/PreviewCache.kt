package com.yanlisdefteri.app.ui.edit

import androidx.compose.ui.graphics.ImageBitmap
import com.yanlisdefteri.core.edit.EditRecipe
import com.yanlisdefteri.imaging.PhotoInput
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext

private const val PREVIEW_EDGE = 2000

/** Tek fotoğraflık önbellek; çağıran sırayı kilitle korur. */
internal class PreviewCache(
    private val opener: PhotoOpener,
) {
    private var path: String? = null
    private var photo: PhotoInput? = null
    private var area: EditRecipe? = null
    private var before: ImageBitmap? = null

    suspend fun photo(originalPath: String): PhotoInput {
        photo?.takeIf { path == originalPath }?.let { return it }
        clear()
        // İptal, açılmış Mat'ı sahipsiz bırakmasın.
        val opened = withContext(NonCancellable) { opener.open(originalPath, PREVIEW_EDGE) }
        path = originalPath
        photo = opened
        return opened
    }

    /** [key] yalnız geometriyi taşıyan orijinal tariftir. */
    fun before(
        key: EditRecipe,
        render: () -> ImageBitmap,
    ): ImageBitmap =
        before?.takeIf { area == key } ?: render().also {
            area = key
            before = it
        }

    fun clear() {
        photo?.bgr?.release()
        photo = null
        path = null
        area = null
        before = null
    }
}
