package com.yanlisdefteri.app.paper

import android.content.ContentResolver
import android.net.Uri
import com.yanlisdefteri.core.sheet.SheetLayout
import com.yanlisdefteri.data.files.FileStore
import com.yanlisdefteri.data.files.StoreFolder
import com.yanlisdefteri.data.settings.SettingsRepository
import com.yanlisdefteri.data.settings.SheetPreferences
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.roundToInt

/** [picks] henüz kaydedilmemiş logoları tutar; depoya yazılsalar sahipsiz dosya temizliği silebilirdi. */
class DataPaperSettingsStore(
    private val repository: SettingsRepository,
    private val files: FileStore,
    private val picks: File,
    private val resolver: ContentResolver,
    private val io: CoroutineDispatcher = Dispatchers.IO,
) : PaperSettingsStore {
    override val settings: Flow<PaperSettings> =
        repository.settings.map { read(it.preferences.sheet) }.distinctUntilChanged()

    init {
        // En yeni seçim, süreç ölünce geri gelen kâğıt ayarları ekranında hâlâ bekliyor olabilir.
        picks
            .listFiles()
            .orEmpty()
            .sortedByDescending { it.lastModified() }
            .drop(1)
            .forEach { it.delete() }
    }

    override suspend fun save(settings: PaperSettings) {
        // Logo dosyası ile ayar arasında iptal gelirse ikisi ayrışmasın.
        withContext(NonCancellable + io) {
            val current =
                repository.settings
                    .first()
                    .preferences.sheet.logoFile
            val logo = settings.logo
            val kept = current?.takeIf { logo != null && logo == storedFile(it) }
            val added = logo?.takeIf { kept == null }?.let(::store)
            val replaced = write(settings, kept ?: added, added)
            replaced?.let { files.delete(listOf(it)) }
            if (added != null) logo?.delete()
        }
    }

    /** Ayarı tek işlemde yazar ve artık kullanılmayan eski logonun yolunu döner. */
    private suspend fun write(
        settings: PaperSettings,
        logoPath: String?,
        added: String?,
    ): String? {
        var replaced: String? = null
        var written = false
        try {
            change { sheet ->
                replaced = sheet.logoFile?.takeIf { it != logoPath && FileStore.isStorePath(it) }
                sheet.copy(
                    title = settings.customTitle.orEmpty(),
                    logoFile = logoPath,
                    showDate = settings.showDate,
                    showName = settings.showName,
                    showPageNumbers = settings.showPageNumber,
                    showCaptions = settings.showSource,
                    gapMm = settings.gapMm.toDouble(),
                    marginMm = settings.marginMm.toDouble(),
                )
            }
            written = true
        } finally {
            if (!written) added?.let { files.delete(listOf(it)) }
        }
        return replaced
    }

    override suspend fun setLayout(layout: SheetLayout) = change { it.copy(layout = layout) }

    override suspend fun setShowQrCode(show: Boolean) = change { it.copy(showQr = show) }

    override suspend fun importLogo(source: Uri): File? {
        var copied: File? = null
        return try {
            withContext(io) { copyLogo(resolver, source, picks).also { copied = it } }
        } catch (e: CancellationException) {
            copied?.delete()
            throw e
        }
    }

    private suspend fun change(transform: (SheetPreferences) -> SheetPreferences) =
        repository.updatePreferences { it.copy(sheet = transform(it.sheet)) }

    private fun store(logo: File): String =
        files.write(StoreFolder.LOGO, "png") { output -> logo.inputStream().use { it.copyTo(output) } }

    private fun storedFile(path: String): File? = path.takeIf(FileStore::isStorePath)?.let(files::file)

    private fun read(sheet: SheetPreferences) =
        PaperSettings(
            layout = sheet.layout,
            customTitle = sheet.title.ifBlank { null },
            logo = sheet.logoFile?.let(::storedFile)?.takeIf { it.isFile },
            showTitle = sheet.showTitle,
            showLogo = sheet.showLogo,
            showSubject = sheet.showSubject,
            showDate = sheet.showDate,
            showName = sheet.showName,
            showPageNumber = sheet.showPageNumbers,
            showSource = sheet.showCaptions,
            showQrCode = sheet.showQr,
            gapMm = sheet.gapMm.roundToInt().coerceIn(PaperSettings.GAP_RANGE),
            marginMm = sheet.marginMm.roundToInt().coerceIn(PaperSettings.MARGIN_RANGE),
        )
}
