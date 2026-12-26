package com.yanlisdefteri.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.preferencesDataStoreFile
import com.yanlisdefteri.data.backup.BackupService
import com.yanlisdefteri.data.backup.ZipBackupService
import com.yanlisdefteri.data.book.BookRepository
import com.yanlisdefteri.data.book.RoomBookRepository
import com.yanlisdefteri.data.db.AppDatabase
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
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.time.Clock

/** Süreç başına bir kez kurulur; aynı ayar dosyası için ikinci DataStore açılamaz. */
class DataContainer internal constructor(
    database: AppDatabase,
    val files: FileStore,
    preferences: DataStore<Preferences>,
    cipher: KeyCipher,
    clock: Clock,
) {
    private val store = NotebookStore(database, files, clock)
    private val settingsStore = DataStoreSettingsRepository(preferences, cipher)

    val photoQueue: PhotoQueueRepository = RoomPhotoQueueRepository(store)
    val questions: QuestionRepository = RoomQuestionRepository(store)
    val reviews: ReviewRepository = RoomReviewRepository(store)
    val exams: ExamRepository = RoomExamRepository(store)
    val books: BookRepository = RoomBookRepository(store)
    val settings: SettingsRepository = settingsStore
    val backup: BackupService = ZipBackupService(store, settingsStore)

    /** Kaydı olmayan eski dosyaları siler; silinen sayısını döner. */
    suspend fun removeOrphanFiles(): Int =
        store.fileLock.withLock {
            val referenced =
                store.db.archive().referencedFiles() +
                    settingsStore.settings
                        .first()
                        .preferences.files
            withContext(store.io) { files.removeOrphans(referenced.toSet(), store.now() - ORPHAN_AGE_MILLIS) }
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
                cipher = AesGcmKeyCipher(AndroidKeystoreKey::get),
                clock = clock,
            )
        }
    }
}
