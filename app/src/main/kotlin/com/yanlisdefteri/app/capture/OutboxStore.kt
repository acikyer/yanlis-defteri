package com.yanlisdefteri.app.capture

import java.io.File
import java.util.Locale
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

private const val PARTIAL = ".part"
private const val NO_PHOTO = "x"

// Kamera kendi geçici dosyasını da bu klasöre yazar; süren çekiminkine dokunulmasın.
private const val STALE_MS = 10 * 60 * 1000L

// Sıra, anahtar ve yerine geçtiği fotoğraf süreç ölse de kaybolmasın diye dosya adındadır.
private val NAME = Regex("""(\d+)_([0-9a-f-]{36})_([0-9A-Za-z-]{1,64})\.jpg""")

// Kimlik dosya adına girer: yol ayracı ya da ayraç karakteri taşıyan kimlik kabul edilmez.
private val PHOTO_ID = Regex("[0-9A-Za-z-]{1,64}")

internal data class StoredShot(
    val file: File,
    val sequence: Long,
    val id: String,
    val replacesPhotoId: String?,
)

internal class OutboxStore(
    private val directory: File,
) {
    private val writing: MutableSet<String> = ConcurrentHashMap.newKeySet()
    private var issued = 0L

    /** Kameranın yazacağı geçici dosyayı ayırır; klasör açılamazsa ya da kimlik dosya adına uymazsa null döner. */
    fun reserve(replacesPhotoId: String?): PendingShot? {
        val usable = directory.mkdirs() || directory.isDirectory
        if (!usable || !isStorable(replacesPhotoId)) return null
        issued = maxOf(issued, stored().maxOfOrNull { it.sequence } ?: 0) + 1
        val id = UUID.randomUUID().toString()
        val name = String.format(Locale.ROOT, "%010d_%s_%s.jpg", issued, id, replacesPhotoId ?: NO_PHOTO)
        val partial = File(directory, name + PARTIAL)
        writing.add(partial.name)
        return PendingShot(partial, StoredShot(File(directory, name), issued, id, replacesPhotoId))
    }

    /** Tamamlanan çekim tek adımda kalıcı adını alır; yarım dosya sıraya giremez. */
    fun commit(shot: PendingShot): Boolean {
        val renamed = shot.file.renameTo(shot.stored.file)
        if (renamed) writing.remove(shot.file.name)
        return renamed
    }

    fun abandon(shot: PendingShot) {
        writing.remove(shot.file.name)
        shot.file.delete()
    }

    private fun isStorable(photoId: String?): Boolean = photoId == null || (photoId != NO_PHOTO && PHOTO_ID.matches(photoId))

    fun scan(): List<StoredShot> {
        val oldest = System.currentTimeMillis() - STALE_MS
        directory
            .listFiles()
            .orEmpty()
            .filter { !NAME.matches(it.name) && it.name !in writing && it.lastModified() < oldest }
            .forEach { it.delete() }
        return stored()
    }

    /** Aynı fotoğraf için [shot]'tan önce çekilip diskte duranlar. */
    fun olderThan(shot: StoredShot): List<StoredShot> =
        stored().filter { it.replacesPhotoId == shot.replacesPhotoId && it.sequence < shot.sequence }

    private fun stored(): List<StoredShot> = directory.listFiles().orEmpty().mapNotNull(::parse)

    private fun parse(file: File): StoredShot? {
        val (sequence, id, photo) = NAME.matchEntire(file.name)?.destructured ?: return null
        return StoredShot(file, sequence.toLong(), id, photo.takeIf { it != NO_PHOTO })
    }
}
