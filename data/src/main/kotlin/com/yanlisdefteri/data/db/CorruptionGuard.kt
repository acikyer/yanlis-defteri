package com.yanlisdefteri.data.db

import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import java.io.File
import java.nio.file.Files

private const val MARKER = ".corrupt-"
private const val RESTORED = "-restored"

/** Saklanan en yeni bozuk defter kopyası; [restored] kopya dururken yedeğin geri yüklendiğini söyler. */
data class CorruptCopy(
    val name: String,
    val restored: Boolean,
)

/** Varsayılan davranış bozuk dosyayı siler; burada kenara alınır. */
internal class CorruptionGuardFactory(
    private val onSetAside: () -> Unit,
) : SupportSQLiteOpenHelper.Factory {
    override fun create(configuration: SupportSQLiteOpenHelper.Configuration): SupportSQLiteOpenHelper {
        val guarded =
            SupportSQLiteOpenHelper.Configuration
                .builder(configuration.context)
                .name(configuration.name)
                .callback(GuardedCallback(configuration.callback, onSetAside))
                .noBackupDirectory(configuration.useNoBackupDirectory)
                .allowDataLossOnRecovery(configuration.allowDataLossOnRecovery)
                .build()
        return FrameworkSQLiteOpenHelperFactory().create(guarded)
    }
}

private class GuardedCallback(
    private val delegate: SupportSQLiteOpenHelper.Callback,
    private val onSetAside: () -> Unit,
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
        // Saat geri alınsa da yeni kopya en yeni sayılmalı.
        val newest = corruptCopyOf(File(path))?.let { copyTime(it.name) } ?: 0L
        val aside = "$path$MARKER${maxOf(System.currentTimeMillis(), newest + 1)}"
        // Kapatma günlük dosyalarını silebildiği için taşıma önce yapılır.
        listOf("", "-wal", "-shm", "-journal").forEach { File(path + it).renameTo(File(aside + it)) }
        if (db.isOpen) db.close()
        onSetAside()
    }
}

/** Kenara alınmış en yeni bozuk veritabanı; yoksa null. */
internal fun corruptCopyOf(database: File): File? {
    val name = Regex(Regex.escape(database.name + MARKER) + "[0-9]+")
    return database.parentFile
        ?.listFiles { file -> name.matches(file.name) }
        ?.maxByOrNull { copyTime(it.name) }
}

internal fun markCorruptCopyRestored(database: File) {
    corruptCopyOf(database)?.let { File(it.path + RESTORED).createNewFile() }
}

internal fun corruptCopyStateOf(database: File): CorruptCopy? =
    corruptCopyOf(database)?.let { CorruptCopy(it.name, File(it.path + RESTORED).exists()) }

/** [newest] ve daha eski kopyaları siler. */
internal fun deleteCorruptCopies(
    database: File,
    newest: String,
) {
    val name = Regex("(" + Regex.escape(database.name + MARKER) + "[0-9]+)(-wal|-shm|-journal|$RESTORED)?")
    val limit = copyTime(newest)
    database.parentFile
        ?.listFiles()
        ?.forEach { file ->
            val copy = name.matchEntire(file.name)?.groupValues?.get(1)
            if (copy != null && copyTime(copy) <= limit) Files.delete(file.toPath())
        }
}

private fun copyTime(name: String): Long = name.substringAfterLast(MARKER).toLong()
