package com.yanlisdefteri.data.backup

import com.yanlisdefteri.data.NotebookStore
import com.yanlisdefteri.data.files.FileStore
import com.yanlisdefteri.data.settings.ArchivedSettings
import com.yanlisdefteri.data.settings.DataStoreSettingsRepository
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable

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
            val journal = BackupNames.json.decodeFromString<RestoreJournal>(store.files.restoreJournal.readText())
            if (applicationId() == journal.token) complete(journal) else abandon(journal)
        }
    }

    suspend fun complete(journal: RestoreJournal) {
        settings.restore(ArchivedSettings(journal.settings.model, journal.settings.preferences))
        store.files.delete(journal.removed)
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
