package com.yanlisdefteri.app.processing.editor

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.core.graphics.scale
import com.yanlisdefteri.data.db.QuestionEntity
import com.yanlisdefteri.data.files.FileStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.IOException
import kotlin.math.roundToInt

/** Kayıtlı soru görselini yapay zekâya gidecek JPEG'e çevirir; dosya yoksa null. */
internal class QuestionJpegReader(
    private val files: FileStore,
) {
    suspend fun read(question: QuestionEntity): ByteArray? =
        withContext(Dispatchers.IO) {
            val file = files.file(question.imageFile)
            if (!file.isFile) {
                null
            } else {
                val bitmap = BitmapFactory.decodeFile(file.path) ?: throw IOException("Soru görseli açılamadı")
                jpeg(bitmap)
            }
        }

    private fun jpeg(source: Bitmap): ByteArray {
        val scale = VISION_LONG_SIDE.toDouble() / maxOf(source.width, source.height)
        val scaled =
            if (scale < 1) {
                val width = maxOf(1, (source.width * scale).roundToInt())
                source.scale(width, maxOf(1, (source.height * scale).roundToInt()))
            } else {
                source
            }
        try {
            val output = ByteArrayOutputStream()
            if (!scaled.compress(Bitmap.CompressFormat.JPEG, VISION_QUALITY, output)) {
                throw IOException("Soru görseli kodlanamadı")
            }
            return output.toByteArray()
        } finally {
            if (scaled !== source) scaled.recycle()
            source.recycle()
        }
    }
}
