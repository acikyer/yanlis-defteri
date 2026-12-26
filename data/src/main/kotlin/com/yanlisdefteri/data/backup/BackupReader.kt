package com.yanlisdefteri.data.backup

import com.yanlisdefteri.data.db.AppDatabase
import com.yanlisdefteri.data.files.FileStore
import kotlinx.coroutines.ensureActive
import kotlinx.serialization.SerializationException
import java.io.EOFException
import java.io.File
import java.io.FileOutputStream
import java.io.InputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipException
import java.util.zip.ZipInputStream
import kotlin.coroutines.CoroutineContext

/** Tamamı doğrulanmış, geçici klasöre açılmış yedek. */
internal class StagedBackup(
    val data: NotebookData,
    val settings: BackupSettings,
    val directory: File,
    val missing: Set<String>,
) {
    val paths: List<String> = (data.files + settings.preferences.files).distinct()

    fun file(path: String): File = File(directory, BackupNames.FILES + path)
}

internal class BackupReader(
    private val files: FileStore,
    private val limits: BackupLimits,
) {
    fun read(
        input: InputStream,
        directory: File,
        context: CoroutineContext,
        progress: BackupProgress,
    ): StagedBackup =
        try {
            validate(directory, extract(ZipInputStream(input), directory, context, progress))
        } catch (e: ZipException) {
            throw BackupException(BackupFailure.CORRUPT, e)
        } catch (e: EOFException) {
            throw BackupException(BackupFailure.CORRUPT, e)
        } catch (e: SerializationException) {
            throw BackupException(BackupFailure.CORRUPT, e)
        } catch (e: IllegalArgumentException) {
            throw BackupException(BackupFailure.CORRUPT, e)
        }

    private fun extract(
        zip: ZipInputStream,
        directory: File,
        context: CoroutineContext,
        progress: BackupProgress,
    ): Map<String, ManifestEntry> {
        val found = LinkedHashMap<String, ManifestEntry>()
        var total = 0L
        var entry: ZipEntry? = zip.nextEntry
        ensureBackup(entry?.name == BackupNames.HEADER, BackupFailure.CORRUPT)
        while (entry != null) {
            val name = entry.name
            checkName(name)
            ensureBackup(name !in found, BackupFailure.CORRUPT)
            ensureBackup(found.size < limits.maxEntries, BackupFailure.TOO_LARGE)
            val target = File(directory, name)
            target.parentFile?.mkdirs()
            var size = 0L
            val sha =
                FileOutputStream(target).use { output ->
                    val digest =
                        zip.copyTracked(output) {
                            context.ensureActive()
                            size += it
                            total += it
                            ensureBackup(size <= limits.maxEntryBytes, BackupFailure.TOO_LARGE)
                            files.requireFreeSpace(it.toLong())
                            progress.report(total, UNKNOWN_TOTAL)
                        }
                    output.fd.sync()
                    digest
                }
            found[name] = ManifestEntry(name, size, sha)
            // Daha yeni yedek tanımadığımız girişler taşıyabilir; sürüm hemen denetlenir.
            if (name == BackupNames.HEADER) checkVersion(target)
            entry = zip.nextEntry
        }
        return found
    }

    private fun checkName(name: String) {
        val fixed = setOf(BackupNames.HEADER, BackupNames.DATA, BackupNames.SETTINGS, BackupNames.MANIFEST)
        val isFile = name.startsWith(BackupNames.FILES) && FileStore.isStorePath(name.removePrefix(BackupNames.FILES))
        ensureBackup(name in fixed || isFile, BackupFailure.UNSAFE_ENTRY)
    }

    private fun checkVersion(header: File) {
        val parsed = BackupNames.headerJson.decodeFromString<BackupHeader>(header.readText())
        val known = parsed.formatVersion <= BackupNames.FORMAT_VERSION && parsed.schemaVersion <= AppDatabase.VERSION
        ensureBackup(known, BackupFailure.NEWER_VERSION)
    }

    private fun validate(
        directory: File,
        found: Map<String, ManifestEntry>,
    ): StagedBackup {
        ensureBackup(BackupNames.MANIFEST in found, BackupFailure.CORRUPT)
        val manifest = BackupNames.json.decodeFromString<Manifest>(File(directory, BackupNames.MANIFEST).readText())
        val listed = manifest.entries.associateBy { it.name }
        val actual = found - setOf(BackupNames.HEADER, BackupNames.MANIFEST)
        ensureBackup(actual.keys.containsAll(listed.keys), BackupFailure.MISSING_FILE)
        ensureBackup(actual == listed, BackupFailure.CORRUPT)
        ensureBackup(BackupNames.DATA in actual && BackupNames.SETTINGS in actual, BackupFailure.MISSING_FILE)
        val staged =
            StagedBackup(
                BackupNames.json.decodeFromString<NotebookData>(File(directory, BackupNames.DATA).readText()),
                BackupNames.json.decodeFromString<BackupSettings>(File(directory, BackupNames.SETTINGS).readText()),
                directory,
                manifest.missing.toSet(),
            )
        ensureBackup(staged.missing.all(FileStore::isStorePath), BackupFailure.UNSAFE_ENTRY)
        ensureBackup(staged.missing.none { BackupNames.FILES + it in actual }, BackupFailure.CORRUPT)
        val complete = staged.paths.all { it in staged.missing || BackupNames.FILES + it in actual }
        ensureBackup(complete, BackupFailure.MISSING_FILE)
        return staged
    }

    private companion object {
        const val UNKNOWN_TOTAL = -1L
    }
}
