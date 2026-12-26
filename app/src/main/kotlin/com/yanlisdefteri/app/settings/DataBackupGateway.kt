package com.yanlisdefteri.app.settings

import android.content.Context
import android.database.sqlite.SQLiteFullException
import android.net.Uri
import android.system.ErrnoException
import android.system.OsConstants
import android.util.Log
import com.yanlisdefteri.app.documents.DocumentTarget
import com.yanlisdefteri.app.time.SystemZoneClock
import com.yanlisdefteri.data.backup.BackupException
import com.yanlisdefteri.data.backup.BackupFailure
import com.yanlisdefteri.data.backup.BackupService
import com.yanlisdefteri.data.files.InsufficientSpaceException
import com.yanlisdefteri.data.settings.SettingsRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.util.UUID
import java.util.zip.ZipException
import java.util.zip.ZipInputStream

private const val TAG = "Backup"
private const val TEMPORARY_DIRECTORY = "backup"
private const val FIRST_ENTRY = "header.json"

// Tek çubukta önbelleğe yazma ile hedefe kopyanın payı.
private const val WRITE_SHARE = 0.7f

// data tarafında "hiç yedeklenmedi"ye dönüş yok; bu değer onu temsil eder.
private const val NEVER = 0L

// Açılış temizliği ve yedekler aynı klasörü kullanır; biri ötekinin dosyasını silmesin.
private val temporaryLock = Mutex()

/** Süreç yedek alırken öldüyse önbellekte kalan geçici dosyaları siler. */
suspend fun clearBackupLeftovers(
    context: Context,
    dispatcher: CoroutineDispatcher = Dispatchers.IO,
) {
    temporaryLock.withLock { withContext(dispatcher) { deleteTemporaryDirectory(context) } }
}

private fun deleteTemporaryDirectory(context: Context) {
    val directory = File(context.cacheDir, TEMPORARY_DIRECTORY)
    if (directory.exists() && !directory.deleteRecursively()) Log.w(TAG, "Geçici yedek silinemedi")
}

class DataBackupGateway(
    context: Context,
    private val backup: BackupService,
    private val settings: SettingsRepository,
    private val gate: ProcessingGate,
    private val clock: Clock = SystemZoneClock(),
    private val dispatcher: CoroutineDispatcher = Dispatchers.IO,
) : BackupGateway {
    private val context = context.applicationContext

    override val lastBackup: Flow<LocalDate?> =
        settings.settings
            .map { it.lastBackupAt?.takeIf { at -> at > NEVER }?.let(::dayOf) }
            .catch { error -> Log.e(TAG, "Son yedek tarihi okunamadı", error) }
            .flowOn(dispatcher)

    override suspend fun create(
        target: Uri,
        onProgress: (Float?) -> Unit,
    ): BackupResult = attempt(exporting = true) { export(target, onProgress) }

    override suspend fun restore(
        source: Uri,
        onProgress: (Float?) -> Unit,
    ): BackupResult =
        attempt(exporting = false) {
            if (!looksLikeBackup(source)) return@attempt BackupResult.Failure(BackupError.NOT_A_BACKUP)
            gate.whilePaused {
                open(source).use { input ->
                    backup.restore(input) { done, total -> onProgress(fraction(done, total)) }
                }
            }
            BackupResult.Success
        }

    // Sağlayıcı, dosya ve veritabanı hataları farklı türlerde gelir; hepsi kullanıcıya sonuç olarak söylenir.
    @Suppress("TooGenericExceptionCaught")
    private suspend fun attempt(
        exporting: Boolean,
        work: suspend () -> BackupResult,
    ): BackupResult =
        try {
            withContext(dispatcher) { work() }
        } catch (error: CancellationException) {
            throw error
        } catch (error: Exception) {
            Log.e(TAG, "Yedek işlemi başarısız", error)
            BackupResult.Failure(errorOf(error, exporting))
        }

    private suspend fun export(
        target: Uri,
        onProgress: (Float?) -> Unit,
    ): BackupResult {
        val document = DocumentTarget(context, target)
        val wasEmpty = document.isEmpty()
        var previous: Long? = null
        var writing = false
        var done = false
        try {
            temporaryLock.withLock {
                previous = settings.settings.first().lastBackupAt ?: NEVER
                try {
                    val archive = writeTemporary(onProgress)
                    currentCoroutineContext().ensureActive()
                    document.openForWrite().use { output ->
                        writing = true
                        copy(archive, output, onProgress)
                    }
                } finally {
                    deleteTemporaryDirectory(context)
                }
            }
            // Son baytta gelen iptal de iptaldir; yoksa "iptal" denip dosya ve tarih kalır.
            currentCoroutineContext().ensureActive()
            done = true
        } finally {
            if (!done) {
                if (writing || wasEmpty) document.delete()
                previous?.let { withContext(NonCancellable) { rollBackLastBackup(it) } }
            }
        }
        return BackupResult.Success
    }

    private suspend fun writeTemporary(onProgress: (Float?) -> Unit): File {
        deleteTemporaryDirectory(context)
        val directory = File(context.cacheDir, TEMPORARY_DIRECTORY)
        if (!directory.mkdirs() && !directory.isDirectory) throw IOException("Geçici klasör açılamadı")
        val file = File(directory, "${UUID.randomUUID()}.zip")
        file.outputStream().use { output ->
            backup.export(output) { done, total -> onProgress(fraction(done, total)?.times(WRITE_SHARE)) }
        }
        return file
    }

    private suspend fun copy(
        source: File,
        output: OutputStream,
        onProgress: (Float?) -> Unit,
    ) {
        val total = source.length()
        var done = 0L
        val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
        source.inputStream().use { input ->
            var read = input.read(buffer)
            while (read >= 0) {
                currentCoroutineContext().ensureActive()
                output.write(buffer, 0, read)
                done += read
                fraction(done, total)?.let { onProgress(WRITE_SHARE + it * (1 - WRITE_SHARE)) }
                read = input.read(buffer)
            }
        }
    }

    // export başarıda tarihi hemen yazıyor; hedefe ulaşmayan yedek "son yedek" sayılmamalı.
    private suspend fun rollBackLastBackup(previous: Long) {
        try {
            val current = settings.settings.first().lastBackupAt ?: NEVER
            if (current != previous) settings.markBackedUp(previous)
        } catch (error: IOException) {
            Log.e(TAG, "Son yedek tarihi geri alınamadı", error)
        }
    }

    private fun open(source: Uri): InputStream =
        context.contentResolver.openInputStream(source) ?: throw IOException("Belge açılamadı")

    private fun looksLikeBackup(source: Uri): Boolean =
        ZipInputStream(open(source)).use { zip ->
            try {
                zip.nextEntry?.name == FIRST_ENTRY
            } catch (error: ZipException) {
                Log.w(TAG, "Dosya zip olarak okunamadı", error)
                false
            }
        }

    private fun dayOf(millis: Long): LocalDate = Instant.ofEpochMilli(millis).atZone(clock.zone).toLocalDate()
}

private fun fraction(
    done: Long,
    total: Long,
): Float? = if (total > 0) (done.toFloat() / total).coerceIn(0f, 1f) else null

private fun errorOf(
    error: Exception,
    exporting: Boolean,
): BackupError =
    when {
        generateSequence<Throwable>(error) { it.cause }.any(::isOutOfSpace) -> BackupError.NO_SPACE
        error is BackupException -> errorOf(error.failure, exporting)
        else -> BackupError.UNREADABLE
    }

private fun isOutOfSpace(error: Throwable): Boolean =
    error is InsufficientSpaceException ||
        error is SQLiteFullException ||
        (error as? ErrnoException)?.errno == OsConstants.ENOSPC ||
        error.message?.contains("ENOSPC") == true

private fun errorOf(
    failure: BackupFailure,
    exporting: Boolean,
): BackupError =
    when (failure) {
        // Dışa aktarmada defterdeki dosya, geri yüklemede yedeğin içindeki dosya eksiktir.
        BackupFailure.MISSING_FILE -> if (exporting) BackupError.MISSING_FILE else BackupError.CORRUPT

        BackupFailure.CORRUPT, BackupFailure.UNSAFE_ENTRY -> BackupError.CORRUPT

        BackupFailure.NEWER_VERSION -> BackupError.NEWER_VERSION

        BackupFailure.TOO_LARGE -> BackupError.TOO_LARGE
    }
