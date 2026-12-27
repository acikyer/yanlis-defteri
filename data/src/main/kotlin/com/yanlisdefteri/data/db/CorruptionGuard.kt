package com.yanlisdefteri.data.db

import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import java.io.File
import java.nio.file.Files

private const val MARKER = ".corrupt-"

/** Varsayılan davranış bozuk dosyayı siler; burada kenara alınır. */
internal class CorruptionGuardFactory : SupportSQLiteOpenHelper.Factory {
    override fun create(configuration: SupportSQLiteOpenHelper.Configuration): SupportSQLiteOpenHelper {
        val guarded =
            SupportSQLiteOpenHelper.Configuration
                .builder(configuration.context)
                .name(configuration.name)
                .callback(GuardedCallback(configuration.callback))
                .noBackupDirectory(configuration.useNoBackupDirectory)
                .allowDataLossOnRecovery(configuration.allowDataLossOnRecovery)
                .build()
        return FrameworkSQLiteOpenHelperFactory().create(guarded)
    }
}

private class GuardedCallback(
    private val delegate: SupportSQLiteOpenHelper.Callback,
) : SupportSQLiteOpenHelper.Callback(delegate.version) {
    override fun onConfigure(db: SupportSQLiteDatabase) = delegate.onConfigure(db)

    override fun onCreate(db: SupportSQLiteDatabase) = delegate.onCreate(db)

    override fun onUpgrade(
        db: SupportSQLiteDatabase,
        oldVersion: Int,
        newVersion: Int,
    ) = delegate.onUpgrade(db, oldVersion, newVersion)

    override fun onDowngrade(
        db: SupportSQLiteDatabase,
        oldVersion: Int,
        newVersion: Int,
    ) = delegate.onDowngrade(db, oldVersion, newVersion)

    override fun onOpen(db: SupportSQLiteDatabase) = delegate.onOpen(db)

    override fun onCorruption(db: SupportSQLiteDatabase) {
        val path = db.path ?: return
        val aside = "$path$MARKER${System.currentTimeMillis()}"
        // Kapatma günlük dosyalarını silebildiği için taşıma önce yapılır.
        listOf("", "-wal", "-shm", "-journal").forEach { File(path + it).renameTo(File(aside + it)) }
        if (db.isOpen) db.close()
    }
}

/** Kenara alınmış en yeni bozuk veritabanı; yoksa null. */
internal fun corruptCopyOf(database: File): File? {
    val name = Regex(Regex.escape(database.name + MARKER) + "[0-9]+")
    return database.parentFile
        ?.listFiles { file -> name.matches(file.name) }
        ?.maxByOrNull { it.name }
}

internal fun deleteCorruptCopies(database: File) {
    val name = Regex(Regex.escape(database.name + MARKER) + "[0-9]+(-wal|-shm|-journal)?")
    database.parentFile
        ?.listFiles { file -> name.matches(file.name) }
        ?.forEach { Files.delete(it.toPath()) }
}
