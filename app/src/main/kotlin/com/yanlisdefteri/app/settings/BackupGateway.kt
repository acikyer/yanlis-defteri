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

interface BackupGateway {
    /** Henüz yedek alınmadıysa null. */
    val lastBackup: Flow<LocalDate?>

    /**
     * [target] seçicinin oluşturduğu boş belgedir. Hata ya da iptalde bu belge silinir, yarım dosya kalmaz.
     * Hatalar sonuç olarak döner; [onProgress] 0..1 arasıdır ve herhangi bir iş parçacığından çağrılabilir.
     */
    suspend fun create(
        target: Uri,
        onProgress: (Float) -> Unit,
    ): BackupResult

    /**
     * Ya her şey yedektekiyle değişir ya da hata/iptalde mevcut defter olduğu gibi kalır.
     * API anahtarı yedekte bulunmaz; telefondaki anahtar korunur ya da boş kalır.
     */
    suspend fun restore(
        source: Uri,
        onProgress: (Float) -> Unit,
    ): BackupResult
}
