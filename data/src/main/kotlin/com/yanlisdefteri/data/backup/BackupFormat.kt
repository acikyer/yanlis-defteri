package com.yanlisdefteri.data.backup

import com.yanlisdefteri.data.db.BatchEntity
import com.yanlisdefteri.data.db.BookEntity
import com.yanlisdefteri.data.db.ExamEntity
import com.yanlisdefteri.data.db.ExamItemEntity
import com.yanlisdefteri.data.db.PhotoEntity
import com.yanlisdefteri.data.db.QuestionEntity
import com.yanlisdefteri.data.db.QuestionFeaturesEntity
import com.yanlisdefteri.data.db.ReviewEntity
import com.yanlisdefteri.data.settings.UserPreferences
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.IOException

enum class BackupFailure {
    /** Zip bozuk, yarım ya da içerik tutarsız. */
    CORRUPT,
    MISSING_FILE,

    /** Daha yeni bir uygulama sürümünün yedeği. */
    NEWER_VERSION,

    /** Klasör dışına yazmaya çalışan ya da beklenmeyen giriş. */
    UNSAFE_ENTRY,
    TOO_LARGE,
}

class BackupException(
    val failure: BackupFailure,
    cause: Throwable? = null,
) : IOException("Yedek işlenemedi: $failure", cause)

private const val MAX_ENTRY_BYTES = 100L * 1024 * 1024
private const val MAX_ENTRIES = 100_000

internal fun ensureBackup(
    valid: Boolean,
    failure: BackupFailure,
) {
    if (!valid) throw BackupException(failure)
}

/** Aşılırsa yedek ne alınır ne geri yüklenir. */
data class BackupLimits(
    val maxEntryBytes: Long = MAX_ENTRY_BYTES,
    val maxEntries: Int = MAX_ENTRIES,
)

fun interface BackupProgress {
    fun report(
        doneBytes: Long,
        totalBytes: Long,
    )
}

@Serializable
internal data class BackupHeader(
    val formatVersion: Int,
    val schemaVersion: Int,
    val createdAt: Long,
)

@Serializable
internal data class ManifestEntry(
    val name: String,
    val size: Long,
    val sha256: String,
)

@Serializable
internal data class Manifest(
    val entries: List<ManifestEntry>,
    /** Yedek alınırken telefonda bulunamayan dosyalar. */
    val missing: List<String> = emptyList(),
)

@Serializable
internal data class NotebookData(
    val batches: List<BatchEntity>,
    val photos: List<PhotoEntity>,
    val books: List<BookEntity>,
    val questions: List<QuestionEntity>,
    val questionFeatures: List<QuestionFeaturesEntity>,
    val reviews: List<ReviewEntity>,
    val exams: List<ExamEntity>,
    val examItems: List<ExamItemEntity>,
) {
    val files: List<String>
        get() = photos.map { it.originalFile } + questions.flatMap { it.files }
}

@Serializable
internal data class BackupSettings(
    val model: String,
    val preferences: UserPreferences,
)

internal object BackupNames {
    const val FORMAT_VERSION = 1
    const val HEADER = "header.json"
    const val DATA = "data.json"
    const val SETTINGS = "settings.json"
    const val MANIFEST = "manifest.json"
    const val FILES = "files/"
    val json = Json { encodeDefaults = true }

    // Yeni sürümün ek alanları "daha yeni yedek" denetimine ulaşabilsin.
    val headerJson = Json { ignoreUnknownKeys = true }
}
