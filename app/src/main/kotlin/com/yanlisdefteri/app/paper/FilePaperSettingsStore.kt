package com.yanlisdefteri.app.paper

import android.content.ContentResolver
import android.net.Uri
import android.util.Log
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File

private const val TAG = "PaperSettings"

class FilePaperSettingsStore(
    private val directory: File,
    private val resolver: ContentResolver,
    private val io: CoroutineDispatcher = Dispatchers.IO,
) : PaperSettingsStore {
    private val stored = StoredText(File(directory, "settings.properties"))
    private var broken = false
    private val state = MutableStateFlow(load())
    private val writes = Mutex()

    override val settings: Flow<PaperSettings> = state.asStateFlow()

    init {
        deleteOrphanLogos()
    }

    override suspend fun save(settings: PaperSettings) {
        writes.withLock {
            // Dosya yazıldıktan sonra iptal gelirse akış ile disk ayrışmasın.
            withContext(NonCancellable + io) {
                stored.write(encodeSettings(settings))
                val replaced = state.value.logo
                state.value = settings
                if (replaced != settings.logo) replaced?.delete()
            }
        }
    }

    override suspend fun importLogo(source: Uri): File? {
        var copied: File? = null
        return try {
            withContext(io) { copyLogo(resolver, source, directory).also { copied = it } }
        } catch (e: CancellationException) {
            copied?.delete()
            throw e
        }
    }

    private fun load(): PaperSettings {
        val text = stored.read()
        val decoded = text?.let { decodeSettings(it, directory) }
        broken = stored.readFailed || (text != null && decoded == null)
        if (broken) {
            Log.w(TAG, "Ayar dosyası bozuk; varsayılanlarla açılıyor")
            stored.keepCopy()
        }
        return decoded ?: PaperSettings()
    }

    // Kaydedilmeden kalan logolar silinir; ayar dosyası bozuksa logo kurtarılabilsin diye dokunulmaz.
    private fun deleteOrphanLogos() {
        if (broken) return
        val orphans =
            directory
                .listFiles { file -> file.name.startsWith(LOGO_PREFIX) && file != state.value.logo }
                .orEmpty()
        // En yeni seçim, süreç ölünce geri gelen kâğıt ayarları ekranında hâlâ bekliyor olabilir.
        orphans.sortedByDescending { it.lastModified() }.drop(1).forEach { it.delete() }
    }
}
