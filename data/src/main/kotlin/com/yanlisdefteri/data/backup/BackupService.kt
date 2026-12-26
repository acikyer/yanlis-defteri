package com.yanlisdefteri.data.backup

import android.database.sqlite.SQLiteException
import com.yanlisdefteri.data.NotebookStore
import com.yanlisdefteri.data.db.AppDatabase
import com.yanlisdefteri.data.settings.ArchivedSettings
import com.yanlisdefteri.data.settings.DataStoreSettingsRepository
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.InputStream
import java.io.OutputStream

interface BackupService {
    /** Akışı kapatmaz. İptal edilirse yazılan yarım dosyayı silmek çağıranın işidir. */
    suspend fun export(
        output: OutputStream,
        progress: BackupProgress = BackupProgress { _, _ -> },
    )

    // Çağıran önce işlem sırasını durdurur; toplam boyut bilinmediği için ilerlemede toplam -1 gelir.
    suspend fun restore(
        input: InputStream,
        progress: BackupProgress = BackupProgress { _, _ -> },
    )
}

internal class ZipBackupService(
    private val store: NotebookStore,
    private val settings: DataStoreSettingsRepository,
    private val limits: BackupLimits = BackupLimits(),
) : BackupService {
    private val archive = store.db.archive()

    override suspend fun export(
        output: OutputStream,
        progress: BackupProgress,
    ) {
        store.fileLock.withLock {
            val archived = settings.archived()
            val data = snapshot()
            withContext(store.io) {
                val sources =
                    listOf(
                        textSource(BackupNames.DATA, BackupNames.json.encodeToString(data)),
                        textSource(
                            BackupNames.SETTINGS,
                            BackupNames.json.encodeToString(BackupSettings(archived.model, archived.preferences)),
                        ),
                    ) +
                        (data.files + archived.preferences.files).distinct().map {
                            fileSource(BackupNames.FILES + it, store.files.file(it))
                        }
                val header = BackupHeader(BackupNames.FORMAT_VERSION, AppDatabase.VERSION, store.now())
                writeArchive(output, header, sources, coroutineContext, progress)
            }
        }
        settings.markBackedUp(store.now())
    }

    override suspend fun restore(
        input: InputStream,
        progress: BackupProgress,
    ) {
        store.fileLock.withLock {
            withContext(store.io) {
                store.files.clearStaging()
                val directory = store.files.newStagingDirectory()
                try {
                    val staged = BackupReader(store.files, limits).read(input, directory, coroutineContext, progress)
                    coroutineContext.ensureActive()
                    // Değişim başladıktan sonra iptal yarım defter bırakmasın.
                    withContext(NonCancellable) { swap(staged) }
                } finally {
                    store.files.clearStaging()
                }
            }
        }
    }

    private suspend fun snapshot(): NotebookData =
        store.transaction {
            NotebookData(
                batches = archive.batches(),
                photos = archive.photos(),
                books = archive.books(),
                questions = archive.questions(),
                reviews = archive.reviews(),
                exams = archive.exams(),
                examItems = archive.examItems(),
            )
        }

    /** Yeni dosyalar yeni adlarla yazılır; eski dosyalara ancak kayıtlar değiştikten sonra dokunulur. */
    private suspend fun swap(staged: StagedBackup) {
        val renamed =
            staged.paths.associateWith { path ->
                store.files.newPath(path.substringBefore('/'), path.substringAfter('.', ""))
            }
        val previousSettings = settings.archived()
        val previousFiles = archive.referencedFiles() + previousSettings.preferences.files
        var replaced = false
        try {
            renamed.forEach { (old, new) -> store.files.adopt(staged.file(old), new) }
            settings.restore(ArchivedSettings(staged.settings.model, staged.settings.preferences.renamed(renamed)))
            replaceRows(staged.data.renamed(renamed))
            replaced = true
        } finally {
            if (!replaced) {
                settings.restore(previousSettings)
                store.files.delete(renamed.values)
            }
        }
        store.files.delete(previousFiles)
    }

    private suspend fun replaceRows(data: NotebookData) {
        try {
            store.transaction {
                val database = store.db.openHelper.writableDatabase
                // Soru kendisinden sonra gelen bir soruyu gösterebilir; denetim işlem sonuna bırakılır.
                database.execSQL("PRAGMA defer_foreign_keys = TRUE")
                listOf("exam_items", "exams", "reviews", "questions", "books", "photos", "batches")
                    .forEach { database.execSQL("DELETE FROM $it") }
                store.db.restore().insertBatches(data.batches)
                store.db.restore().insertPhotos(data.photos)
                store.db.restore().insertBooks(data.books)
                store.db.restore().insertQuestions(data.questions)
                store.db.restore().insertReviews(data.reviews)
                store.db.restore().insertExams(data.exams)
                store.db.restore().insertExamItems(data.examItems)
            }
        } catch (e: SQLiteException) {
            throw BackupException(BackupFailure.CORRUPT, e)
        }
        store.db.invalidationTracker.refreshAsync()
    }
}
