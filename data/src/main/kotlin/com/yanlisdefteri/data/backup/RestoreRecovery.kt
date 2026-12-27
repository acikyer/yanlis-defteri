package com.yanlisdefteri.data.backup

import android.util.Log
import com.yanlisdefteri.data.NotebookStore
import com.yanlisdefteri.data.db.corruptCopyOf
import com.yanlisdefteri.data.db.markCorruptCopyRestored
import com.yanlisdefteri.data.files.FileStore
import com.yanlisdefteri.data.settings.ArchivedSettings
import com.yanlisdefteri.data.settings.DataStoreSettingsRepository
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import java.io.File
import java.io.IOException

/** [token] satırlarla aynı işlemde veritabanına yazılır; eşitse değişim kalıcı olmuş demektir. */
@Serializable
internal data class RestoreJournal(
    val token: Int,
    val settings: BackupSettings,
    val added: List<String>,
    val removed: List<String>,
)

internal class RestoreRecovery(
    private val store: NotebookStore,
    private val settings: DataStoreSettingsRepository,
) {
    val pending: Boolean get() = store.files.restoreJournal.exists()

    fun begin(journal: RestoreJournal) {
        store.files.writeRestoreJournal(BackupNames.json.encodeToString(journal))
    }

    // Aşağıdaki işlevler dosya kilidi altında (ya da açılışta, henüz kimse kullanmazken) çağrılır.
    suspend fun recover() {
        if (!pending) return
        withContext(store.io) {
            val journal = readJournal() ?: return@withContext
            // Kenara alınan veritabanı varsa "added" tek kopya olabilir; bozulma ancak applicationId() açınca anlaşılır.
            when {
                applicationId() == journal.token -> complete(journal)
                databaseSetAside() -> setJournalAside()
                else -> abandon(journal)
            }
        }
    }

    // Bozuk günlükte satırların değişip değişmediği bilinemez; hiçbir dosya silinmeden günlük kenara alınır.
    private fun readJournal(): RestoreJournal? =
        try {
            BackupNames.json.decodeFromString<RestoreJournal>(store.files.restoreJournal.readText())
        } catch (e: SerializationException) {
            Log.w("RestoreRecovery", "Geri yükleme günlüğü bozuk, kenara alındı", e)
            setJournalAside()
            null
        }

    private fun databaseSetAside(): Boolean = corruptCopyOf(File(checkNotNull(store.db.openHelper.writableDatabase.path))) != null

    private fun setJournalAside() {
        val aside = store.files.corruptRestoreJournal
        if (!store.files.restoreJournal.renameTo(aside)) throw IOException("Geri yükleme günlüğü taşınamadı.")
    }

    suspend fun complete(journal: RestoreJournal) {
        settings.restore(ArchivedSettings(journal.settings.model, journal.settings.preferences))
        store.files.delete(journal.removed)
        // Günlük silinmeden işaretlenir ki yarıda kesilirse açılışta yeniden denensin.
        markCorruptCopyRestored(File(checkNotNull(store.db.openHelper.writableDatabase.path)))
        store.corruptCopyChanges.update { it + 1 }
        store.files.restoreJournal.delete()
    }

    fun abandon(journal: RestoreJournal) {
        // Eski sürümün yazdığı geçersiz ad açılışı durdurmasın; o adla dosya zaten oluşmadı.
        store.files.delete(journal.added.filter(FileStore::isStorePath))
        store.files.restoreJournal.delete()
    }

    fun applicationId(): Int =
        store.db.openHelper.writableDatabase.query("PRAGMA application_id").use {
            it.moveToFirst()
            it.getInt(0)
        }
}
