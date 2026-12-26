package com.yanlisdefteri.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters

@Database(
    entities = [
        BatchEntity::class,
        PhotoEntity::class,
        QuestionEntity::class,
        BookEntity::class,
        ReviewEntity::class,
        ExamEntity::class,
        ExamItemEntity::class,
    ],
    version = AppDatabase.VERSION,
)
@TypeConverters(Converters::class)
abstract class AppDatabase : RoomDatabase() {
    internal abstract fun photos(): PhotoDao

    internal abstract fun batches(): BatchDao

    internal abstract fun questions(): QuestionDao

    internal abstract fun questionLists(): QuestionListDao

    internal abstract fun restore(): RestoreDao

    internal abstract fun books(): BookDao

    internal abstract fun reviews(): ReviewDao

    internal abstract fun exams(): ExamDao

    internal abstract fun archive(): ArchiveDao

    companion object {
        const val VERSION = 1
        const val NAME = "notebook.db"

        // Yıkıcı geçiş bilerek yok: defter yalnız bu telefonda durur.
        fun open(
            context: Context,
            name: String = NAME,
        ): AppDatabase =
            Room
                .databaseBuilder(context.applicationContext, AppDatabase::class.java, name)
                .openHelperFactory(CorruptionGuardFactory())
                .build()
    }
}
