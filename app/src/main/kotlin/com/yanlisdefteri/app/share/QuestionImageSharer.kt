package com.yanlisdefteri.app.share

import android.app.Activity
import android.content.ClipData
import android.content.Context
import android.content.Intent
import androidx.core.content.FileProvider
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileNotFoundException
import java.io.IOException
import java.text.Normalizer

private const val AUTHORITY_SUFFIX = ".files"
private const val SHARE_DIR = "shared"
private const val DEFAULT_NAME = "Soru"
private const val MAX_NAME_LENGTH = 80
private val UNSAFE_CHARACTERS = Regex("""[\\/:*?"<>|\p{Cntrl}]+""")
private val SPACES = Regex("""\s+""")
private val COMBINING_MARKS = Regex("""\p{Mn}+""")

data class SharedQuestion(
    val questionId: String,
    val imagePath: String?,
    val subject: String?,
    val topic: String?,
)

fun interface QuestionSharer {
    /** Görsel yoksa FileNotFoundException, kopyalanamazsa IOException, alıcı yoksa ActivityNotFoundException atar. */
    suspend fun share(question: SharedQuestion)
}

/** [context] Activity değilse paylaşma penceresi ayrı görevde açılır. */
class QuestionImageSharer(
    private val context: Context,
    private val io: CoroutineDispatcher = Dispatchers.IO,
) : QuestionSharer {
    override suspend fun share(question: SharedQuestion) {
        val copy = withContext(io) { copyForSharing(context.cacheDir, question) }
        val name = "${fileName(question)}.${copy.extension}"
        val uri = FileProvider.getUriForFile(context, context.packageName + AUTHORITY_SUFFIX, copy, name)
        val send =
            Intent(Intent.ACTION_SEND).apply {
                type = if (copy.extension == "png") "image/png" else "image/jpeg"
                putExtra(Intent.EXTRA_STREAM, uri)
                clipData = ClipData.newRawUri(name, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
        val chooser = Intent.createChooser(send, null)
        if (context !is Activity) chooser.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(chooser)
    }

    private fun copyForSharing(
        cacheDir: File,
        question: SharedQuestion,
    ): File {
        val source = question.imagePath?.let(::File)?.takeIf { it.isFile } ?: throw FileNotFoundException()
        val directory = emptied(File(cacheDir, SHARE_DIR))
        val extension = if (source.extension.equals("png", ignoreCase = true)) "png" else "jpg"
        return source.copyTo(File(directory, "${asciiName(fileName(question))}.$extension"))
    }
}

// Alt klasörler başka paylaşımlarındır; yalnız eski görseller silinir.
private fun emptied(directory: File): File {
    if (!directory.isDirectory && !directory.mkdirs()) throw IOException("Paylaşım klasörü açılamadı.")
    val left = directory.listFiles { file -> file.isFile }.orEmpty().filterNot { it.delete() }
    if (left.isNotEmpty()) throw IOException("Eski paylaşım dosyası silinemedi.")
    return directory
}

internal fun fileName(question: SharedQuestion): String {
    val joined = listOfNotNull(question.subject, question.topic).joinToString(" - ")
    return Normalizer
        .normalize(joined, Normalizer.Form.NFC)
        .replace(UNSAFE_CHARACTERS, " ")
        .replace(SPACES, " ")
        .take(MAX_NAME_LENGTH)
        .trim(' ', '.', '-')
        .ifEmpty { DEFAULT_NAME }
}

// Diskteki ad sistem dil ayarından etkilenmesin; alıcı uygulama Türkçe adı sağlayıcıdan okur.
internal fun asciiName(name: String): String =
    Normalizer
        .normalize(name.replace('ı', 'i'), Normalizer.Form.NFD)
        .replace(COMBINING_MARKS, "")
