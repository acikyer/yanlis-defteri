package com.yanlisdefteri.data.backup

import android.database.sqlite.SQLiteConstraintException
import android.database.sqlite.SQLiteException
import android.database.sqlite.SQLiteFullException
import com.yanlisdefteri.data.NotebookStore
import com.yanlisdefteri.data.db.AppDatabase
import com.yanlisdefteri.data.db.ExamEntity
import com.yanlisdefteri.data.db.ExamState
import com.yanlisdefteri.data.files.FileStore
import com.yanlisdefteri.data.files.InsufficientSpaceException
import com.yanlisdefteri.data.settings.ArchivedSettings
import com.yanlisdefteri.data.settings.DataStoreSettingsRepository
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.io.InputStream
import java.io.OutputStream
import kotlin.coroutines.CoroutineContext
import kotlin.random.Random

data class ExportResult(
    /** Telefonda bulunamadığı için yedeğe giremeyen dosya sayısı. */
    val missingFiles: Int,
)

interface BackupService {
    /** Akışı kapatmaz. İptal edilirse yazılan yarım dosyayı silmek çağıranın işidir. */
    suspend fun export(
        output: OutputStream,
        progress: BackupProgress = BackupProgress { _, _ -> },
    ): ExportResult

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
    private val recovery = RestoreRecovery(store, settings)

    override suspend fun export(
        output: OutputStream,
        progress: BackupProgress,
    ): ExportResult {
        val result =
            store.fileLock.withLock {
                recovery.recover()
                val archived = settings.archived()
                val data = snapshot()
                withContext(store.io) { write(output, data, archived, coroutineContext, progress) }
            }
        settings.markBackedUp(store.now())
        return result
    }

    private fun write(
        output: OutputStream,
        data: NotebookData,
        archived: ArchivedSettings,
        context: CoroutineContext,
        progress: BackupProgress,
    ): ExportResult {
        val (present, missing) =
            (data.files + archived.preferences.files).distinct().partition { store.files.file(it).isFile }
        val sources =
            listOf(
                textSource(BackupNames.DATA, BackupNames.json.encodeToString(data)),
                textSource(
                    BackupNames.SETTINGS,
                    BackupNames.json.encodeToString(BackupSettings(archived.model, archived.preferences)),
                ),
            ) + present.map { fileSource(BackupNames.FILES + it, store.files.file(it)) }
        // Geri yüklenemeyecek bir yedek hiç alınmasın.
        val fits = sources.size + FRAME_ENTRIES <= limits.maxEntries && sources.all { it.size <= limits.maxEntryBytes }
        ensureBackup(fits, BackupFailure.TOO_LARGE)
        val header = BackupHeader(BackupNames.FORMAT_VERSION, AppDatabase.VERSION, store.now())
        writeArchive(output, ArchiveContent(header, sources, missing), context, progress)
        return ExportResult(missing.size)
    }

    override suspend fun restore(
        input: InputStream,
        progress: BackupProgress,
    ) {
        store.fileLock.withLock {
            withContext(store.io) {
                recovery.recover()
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
                questionFeatures = archive.questionFeatures(),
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
        // Günlüğe geçersiz ad girerse geri alma da yapılamaz.
        ensureBackup(renamed.values.all(FileStore::isStorePath), BackupFailure.UNSAFE_ENTRY)
        val journal =
            RestoreJournal(
                token = newToken(),
                settings = BackupSettings(staged.settings.model, staged.settings.preferences.renamed(renamed)),
                added = renamed.values.toList(),
                removed = archive.referencedFiles() + settings.archived().preferences.files,
            )
        recovery.begin(journal)
        var replaced = false
        try {
            renamed.filterKeys { it !in staged.missing }.forEach { (old, new) -> store.files.adopt(staged.file(old), new) }
            replaceRows(staged.data.renamed(renamed), journal.token, File(staged.directory, BackupNames.DATA).length())
            replaced = true
        } finally {
            if (!replaced) recovery.abandon(journal)
        }
        recovery.complete(journal)
    }

    private fun newToken(): Int {
        val current = recovery.applicationId()
        return generateSequence { Random.nextInt(1, Int.MAX_VALUE) }.first { it != current }
    }

    private suspend fun replaceRows(
        data: NotebookData,
        token: Int,
        rowBytes: Long,
    ) {
        // SQLite dolu diskte işlemi kendi geri alır; sonraki ROLLBACK hatası asıl nedeni örter.
        var full: SQLiteFullException? = null
        try {
            store.transaction {
                try {
                    writeRows(data, token)
                } catch (e: SQLiteFullException) {
                    full = e
                    throw e
                }
            }
        } catch (e: SQLiteException) {
            throw restoreError(e, full, rowBytes)
        }
        store.db.invalidationTracker.refreshAsync()
    }

    private fun restoreError(
        thrown: SQLiteException,
        full: SQLiteFullException?,
        rowBytes: Long,
    ): Exception {
        val cause = full ?: thrown as? SQLiteFullException
        return when {
            cause != null -> InsufficientSpaceException(rowBytes).apply { initCause(cause) }
            thrown is SQLiteConstraintException -> BackupException(BackupFailure.CORRUPT, thrown)
            else -> thrown
        }
    }

    private suspend fun writeRows(
        data: NotebookData,
        token: Int,
    ) {
        val database = store.db.openHelper.writableDatabase
        // Soru kendisinden sonra gelen bir soruyu gösterebilir; denetim işlem sonuna bırakılır.
        database.execSQL("PRAGMA defer_foreign_keys = TRUE")
        database.execSQL("PRAGMA application_id = $token")
        listOf("exam_items", "exams", "reviews", "question_features", "questions", "books", "photos", "batches")
            .forEach { database.execSQL("DELETE FROM $it") }
        store.db.restore().insertBatches(data.batches)
        store.db.restore().insertPhotos(data.photos)
        store.db.restore().insertBooks(data.books)
        store.db.restore().insertQuestions(data.questions)
        store.db.restore().insertQuestionFeatures(data.questionFeatures)
        store.db.restore().insertReviews(data.reviews)
        // Süren deneme başka bir açılışın sayacıyla ölçülemez.
        store.db.restore().insertExams(
            data.exams.map { if (it.state == ExamState.RUNNING) it.copy(bootCount = ExamEntity.UNKNOWN_BOOT) else it },
        )
        store.db.restore().insertExamItems(data.examItems)
    }

    private companion object {
        // Başlık ve döküm girişleri.
        const val FRAME_ENTRIES = 2
    }
}
