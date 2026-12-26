package com.yanlisdefteri.app.settings

import android.net.Uri
import kotlinx.coroutines.flow.Flow
import java.time.LocalDate

enum class BackupError { NO_SPACE, UNREADABLE, NOT_A_BACKUP, CORRUPT, NEWER_VERSION }

sealed interface BackupResult {
    data object Success : BackupResult

    data class Failure(
        val error: BackupError,
    ) : BackupResult
}

/** Hatalar sonuç olarak döner; onProgress 0..1 arasıdır ve herhangi bir iş parçacığından çağrılabilir. */
interface BackupGateway {
    /** Henüz yedek alınmadıysa null. */
    val lastBackup: Flow<LocalDate?>

    /** Önbellekte tamamlanıp kopyalanır; kopyadan önceki hatada yalnız boş [target], sonrakinde yarım dosya silinir. */
    suspend fun create(
        target: Uri,
        onProgress: (Float) -> Unit,
    ): BackupResult

    /** Ya tümü değişir ya da hata/iptalde defter aynı kalır. API anahtarı yedekte yoktur; telefondaki korunur ya da boş kalır. */
    suspend fun restore(
        source: Uri,
        onProgress: (Float) -> Unit,
    ): BackupResult
}
