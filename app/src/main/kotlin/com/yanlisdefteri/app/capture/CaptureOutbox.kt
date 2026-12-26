package com.yanlisdefteri.app.capture

import android.net.Uri
import android.util.Log
import com.yanlisdefteri.data.db.PhotoSource
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException

private const val TAG = "CaptureOutbox"

enum class IntakeFailure { STORAGE, UNREADABLE, ADD }

/** [attempt] her başarısızlıkta artar; aynı çekimin yeni hatası eskisinden ayrılır. */
data class FailedShot(
    val id: String,
    val replacesPhotoId: String?,
    val failure: IntakeFailure,
    val attempt: Int,
)

data class OutboxState(
    val failed: List<FailedShot> = emptyList(),
    /** Bu süreçte sıraya girmiş çekimler. */
    val added: Set<String> = emptySet(),
)

/** Kameranın [file] dosyasına yazdığı, henüz tamamlanmamış çekim. */
class PendingShot internal constructor(
    val file: File,
    internal val stored: StoredShot,
) {
    val id: String get() = stored.id
}

/** Çekimleri diskte bekletip sırayla ekler; yalnız ana iş parçacığından çağrılır, uygulamada tek örnektir. */
@Suppress("TooManyFunctions") // Dışa açık yüz küçük; gerisi tek durumu koruyan yardımcılardır.
class CaptureOutbox(
    directory: File,
    private val intake: PhotoIntake,
    private val scope: CoroutineScope,
    private val io: CoroutineDispatcher = Dispatchers.IO,
    private val main: CoroutineDispatcher = Dispatchers.Main.immediate,
) {
    private class Waiting(
        val shot: StoredShot,
        val after: Job? = null,
    )

    private val store = OutboxStore(directory)
    private val waiting = mutableListOf<Waiting>()
    private val failed = mutableMapOf<String, Pair<StoredShot, FailedShot>>()
    private val added = mutableSetOf<String>()
    private val discarded = mutableSetOf<String>()

    // Yeniden çekilen fotoğraf başına görülen en yeni çekimin sırası.
    private val newest = mutableMapOf<String, Long>()
    private var active: String? = null
    private var draining = false
    private var attempts = 0

    private val mutableState = MutableStateFlow(OutboxState())
    val state: StateFlow<OutboxState> = mutableState.asStateFlow()

    fun open(replacesPhotoId: String?): PendingShot? = store.reserve(replacesPhotoId)

    /** [beforeAdd] işi bitmeden dosya eklenmez ve silinmez. Dosya adlandırılamazsa false döner. */
    fun commit(
        shot: PendingShot,
        beforeAdd: (File) -> Job? = { null },
    ): Boolean {
        if (!store.commit(shot)) return false
        note(shot.stored)
        if (isSuperseded(shot.stored)) {
            // Daha yenisinin üstüne yazmasın; onu bekleyen ekran da kilitli kalmasın diye eklenmiş sayılır.
            forget(shot.stored).delete()
            added.add(shot.id)
        } else {
            dropOlder(shot.stored)
            waiting.add(Waiting(shot.stored, beforeAdd(shot.stored.file)))
        }
        publish()
        drain()
        return true
    }

    fun abandon(shot: PendingShot) = store.abandon(shot)

    /** Diskte kalan çekimleri yeniden dener; o an eklenmekte olanı ikinci kez almaz. */
    fun resume() {
        scope.launch(main) {
            val found = withContext(io) { store.scan() }
            // En yeniden başlanır: aynı fotoğrafın eski çekimleri sıraya girmeden elenir.
            found.filter(::isIdle).sortedByDescending { it.sequence }.forEach {
                failed.remove(it.id)
                if (isSuperseded(it)) {
                    forget(it).delete()
                } else {
                    note(it)
                    waiting.add(Waiting(it))
                }
            }
            publish()
            drain()
        }
    }

    fun retry() {
        waiting.addAll(failed.values.map { Waiting(it.first) })
        failed.clear()
        publish()
        drain()
    }

    fun discard(ids: Collection<String>) {
        val files = ids.mapNotNull { id -> failed.remove(id)?.first }.map(::forget)
        delete(files)
        publish()
    }

    private fun note(shot: StoredShot) {
        val photoId = shot.replacesPhotoId ?: return
        newest[photoId] = maxOf(shot.sequence, newest[photoId] ?: 0)
    }

    private fun isSuperseded(shot: StoredShot): Boolean = shot.sequence < (newest[shot.replacesPhotoId] ?: 0)

    // Eskisi yeni kalıcı ad aldıktan sonra beklemeden silinir: süreç ölse de geri gelemez; eklenmekte olan [process] işidir.
    private fun dropOlder(shot: StoredShot) {
        if (shot.replacesPhotoId == null) return
        val old = store.olderThan(shot).filter { it.id != active }
        val ids = old.map { it.id }.toSet()
        waiting.removeAll { it.shot.id in ids }
        ids.forEach(failed::remove)
        old.forEach { forget(it).delete() }
    }

    private fun forget(shot: StoredShot): File {
        discarded.add(shot.id)
        return shot.file
    }

    private fun delete(files: List<File>) {
        if (files.isNotEmpty()) scope.launch(io) { files.forEach { it.delete() } }
    }

    // Tarama arka planda sürerken biten ya da silinen çekim geri gelmesin.
    private fun isIdle(shot: StoredShot): Boolean =
        shot.id != active &&
            shot.id !in added &&
            shot.id !in discarded &&
            waiting.none { it.shot.id == shot.id } &&
            shot.file.exists()

    private fun drain() {
        if (draining) return
        draining = true
        scope.launch(main) {
            try {
                while (true) {
                    val next = waiting.minByOrNull { it.shot.sequence } ?: break
                    waiting.remove(next)
                    process(next)
                }
            } finally {
                active = null
                draining = false
            }
        }
    }

    private suspend fun process(next: Waiting) {
        val shot = next.shot
        active = shot.id
        next.after?.join()
        val failure = add(shot)
        if (failure == null) {
            withContext(io) { shot.file.delete() }
            added.add(shot.id)
        } else if (isSuperseded(shot)) {
            // Daha yenisi varken yeniden denenirse onun üstüne yazar; sıradaki çekimden önce silinir.
            val file = forget(shot)
            withContext(io) { file.delete() }
        } else {
            failed[shot.id] = shot to FailedShot(shot.id, shot.replacesPhotoId, failure, ++attempts)
        }
        active = null
        publish()
    }

    @Suppress("TooGenericExceptionCaught") // Veritabanı hataları dahil her hata kullanıcıya gösterilip yeniden denenmeli.
    private suspend fun add(shot: StoredShot): IntakeFailure? =
        try {
            val summary =
                intake.add(
                    images = listOf(Uri.fromFile(shot.file)),
                    source = PhotoSource.CAMERA,
                    replacesPhotoId = shot.replacesPhotoId,
                    requestKey = shot.id,
                )
            if (summary.unreadableCount > 0 || summary.photoIds.isEmpty()) IntakeFailure.UNREADABLE else null
        } catch (e: IOException) {
            Log.w(TAG, "Fotoğraf kopyalanamadı", e)
            IntakeFailure.STORAGE
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Fotoğraf sıraya eklenemedi", e)
            IntakeFailure.ADD
        }

    private fun publish() {
        val ordered = failed.values.sortedBy { it.first.sequence }.map { it.second }
        mutableState.value = OutboxState(ordered, added.toSet())
    }
}
