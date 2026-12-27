package com.yanlisdefteri.data

import android.content.Context
import android.database.sqlite.SQLiteException
import android.util.Log
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.preferencesDataStoreFile
import com.yanlisdefteri.data.backup.BackupService
import com.yanlisdefteri.data.backup.RestoreRecovery
import com.yanlisdefteri.data.backup.ZipBackupService
import com.yanlisdefteri.data.book.BookRepository
import com.yanlisdefteri.data.book.RoomBookRepository
import com.yanlisdefteri.data.db.AppDatabase
import com.yanlisdefteri.data.db.CorruptCopy
import com.yanlisdefteri.data.db.corruptCopyOf
import com.yanlisdefteri.data.db.corruptCopyStateOf
import com.yanlisdefteri.data.db.deleteCorruptCopies
import com.yanlisdefteri.data.exam.AndroidBootClock
import com.yanlisdefteri.data.exam.BootClock
import com.yanlisdefteri.data.exam.ExamRepository
import com.yanlisdefteri.data.exam.RoomExamRepository
import com.yanlisdefteri.data.files.FileStore
import com.yanlisdefteri.data.question.QuestionRepository
import com.yanlisdefteri.data.question.RoomQuestionRepository
import com.yanlisdefteri.data.queue.PhotoQueueRepository
import com.yanlisdefteri.data.queue.RoomPhotoQueueRepository
import com.yanlisdefteri.data.review.ReviewRepository
import com.yanlisdefteri.data.review.RoomReviewRepository
import com.yanlisdefteri.data.settings.AesGcmKeyCipher
import com.yanlisdefteri.data.settings.AndroidKeystoreKey
import com.yanlisdefteri.data.settings.DataStoreSettingsRepository
import com.yanlisdefteri.data.settings.KeyCipher
import com.yanlisdefteri.data.settings.SettingsRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import java.time.Clock

/** Süreç başına bir kez kurulur; aynı ayar dosyası için ikinci DataStore açılamaz. */
class DataContainer internal constructor(
    database: AppDatabase,
    val files: FileStore,
    preferences: DataStore<Preferences>,
    cipher: KeyCipher,
    clock: Clock,
    boot: BootClock,
) {
    private val store = NotebookStore(database, files, clock)
    private val settingsStore = DataStoreSettingsRepository(preferences, cipher)

    val photoQueue: PhotoQueueRepository = RoomPhotoQueueRepository(store)
    val questions: QuestionRepository = RoomQuestionRepository(store)
    val reviews: ReviewRepository = RoomReviewRepository(store)
    val exams: ExamRepository = RoomExamRepository(store, boot)
    val books: BookRepository = RoomBookRepository(store, settingsStore)
    val settings: SettingsRepository = settingsStore
    val backup: BackupService = ZipBackupService(store, settingsStore)

    private val recovery = RestoreRecovery(store, settingsStore)

    init {
        // Yarım kalmış geri yükleme, ekranlar veriyi okumadan önce sonuçlandırılır.
        if (recovery.pending) {
            try {
                runBlocking(store.io) { recovery.recover() }
            } catch (e: IOException) {
                postponeRecovery(e)
            } catch (e: SQLiteException) {
                postponeRecovery(e)
            }
        }
    }

    // Günlük durur; yedek ve temizlik işlemleri yeniden dener.
    private fun postponeRecovery(cause: Exception) {
        Log.w("DataContainer", "Yarım geri yükleme tamamlanamadı", cause)
    }

    /** Bozulduğu için kenara alınan veritabanı; boşsa bozulma yaşanmamıştır. */
    suspend fun corruptDatabaseCopy(): File? = withContext(store.io) { corruptCopyOf(databaseFile()) }

    val corruptCopyState: Flow<CorruptCopy?> =
        store.corruptCopyChanges.map { withContext(store.io) { corruptCopyStateOf(databaseFile()) } }

    // Kopya silinince eski defterin dosyaları yetim sayılabilir; yalnız kullanıcı uyarıyı kapatınca çağrılır.
    suspend fun dismissCorruptDatabase(seenCopy: String) =
        store.fileLock.withLock {
            withContext(store.io) { deleteCorruptCopies(databaseFile(), seenCopy) }
            store.corruptCopyChanges.update { it + 1 }
            try {
                // Kullanıcı silmeyi onayladı; boş defter eski fotoğrafları tutmaz.
                removeOrphansLocked(keepWhenEmpty = false)
            } catch (e: IOException) {
                // Kopya silindi; kalan dosyaları sonraki temizlik yeniden dener.
                Log.w("DataContainer", "Eski dosyalar temizlenemedi", e)
            } catch (e: SQLiteException) {
                // Yeni defter de okunamıyorsa fotoğraflar durur; uygulama çökmez.
                Log.w("DataContainer", "Defter okunamadı, eski dosyalar silinmedi", e)
            }
        }

    // Bozulma ancak açılınca anlaşılır; açılamazsa ekranlar bunu dosya hatası olarak karşılar.
    private fun databaseFile(): File =
        try {
            File(checkNotNull(store.db.openHelper.writableDatabase.path))
        } catch (e: SQLiteException) {
            throw IOException("Defter açılamadı", e)
        }

    /** Kaydı olmayan eski dosyaları siler; silinen sayısını döner. */
    suspend fun removeOrphanFiles(): Int {
        // Uzun yedek işlem işini bekletmesin; sonraki sıra bitişi yeniden dener.
        if (!store.fileLock.tryLock()) return 0
        return try {
            removeOrphansLocked(keepWhenEmpty = true)
        } finally {
            store.fileLock.unlock()
        }
    }

    private suspend fun removeOrphansLocked(keepWhenEmpty: Boolean): Int {
        recovery.recover()
        withContext(store.io) { files.clearStaging() }
        val rows = store.db.archive().referencedFiles()
        // Boş ya da bozulmuş bir defterde "yetim" görünen dosyalar tek kopya olabilir.
        if ((keepWhenEmpty && rows.isEmpty()) || corruptDatabaseCopy() != null) return 0
        val referenced =
            rows +
                settingsStore.settings
                    .first()
                    .preferences.files
        return withContext(store.io) { files.removeOrphans(referenced.toSet(), store.now() - ORPHAN_AGE_MILLIS) }
    }

    companion object {
        private const val ORPHAN_AGE_MILLIS = 60L * 60 * 1000

        fun create(
            context: Context,
            clock: Clock = Clock.systemDefaultZone(),
        ): DataContainer {
            val app = context.applicationContext
            return DataContainer(
                database = AppDatabase.open(app),
                files = FileStore(app.filesDir, app.cacheDir),
                preferences = PreferenceDataStoreFactory.create { app.preferencesDataStoreFile("settings") },
                cipher = AesGcmKeyCipher(AndroidKeystoreKey::delete, AndroidKeystoreKey::get),
                clock = clock,
                boot = AndroidBootClock(app),
            )
        }
    }
}
