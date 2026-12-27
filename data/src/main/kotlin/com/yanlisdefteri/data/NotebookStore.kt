package com.yanlisdefteri.data

import androidx.room.withTransaction
import com.yanlisdefteri.data.db.AppDatabase
import com.yanlisdefteri.data.files.FileStore
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.time.Clock
import java.time.LocalDate

/** Depoların ortak parçaları: veritabanı, dosyalar, saat ve dosya silme kilidi. */
internal class NotebookStore(
    val db: AppDatabase,
    val files: FileStore,
    val clock: Clock,
    val io: CoroutineDispatcher = Dispatchers.IO,
) {
    // Yedek alınırken dosyalar silinmesin diye silme ve yedek aynı kilidi kullanır.
    val fileLock = Mutex()

    // Kopya durumu dosyada tutulur; değiştiğinde izleyenler bununla uyandırılır.
    val corruptCopyChanges = MutableStateFlow(0)

    fun now(): Long = clock.millis()

    fun today(): LocalDate = LocalDate.now(clock)

    fun dayOf(millis: Long): LocalDate =
        java.time.Instant
            .ofEpochMilli(millis)
            .atZone(clock.zone)
            .toLocalDate()

    suspend fun <T> transaction(block: suspend () -> T): T = db.withTransaction(block)

    /** Yalnız kayıtlar kalıcı olduktan sonra çağrılır. */
    suspend fun deleteFiles(paths: Collection<String>) {
        if (paths.isEmpty()) return
        fileLock.withLock { withContext(io) { files.delete(paths) } }
    }
}
