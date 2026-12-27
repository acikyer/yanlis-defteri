package com.yanlisdefteri.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.test.core.app.ApplicationProvider
import com.yanlisdefteri.core.edit.EditRecipe
import com.yanlisdefteri.data.db.AppDatabase
import com.yanlisdefteri.data.db.PhotoSource
import com.yanlisdefteri.data.exam.BootClock
import com.yanlisdefteri.data.files.FileStore
import com.yanlisdefteri.data.files.StoreFolder
import com.yanlisdefteri.data.question.AiTags
import com.yanlisdefteri.data.question.NewQuestion
import com.yanlisdefteri.data.question.QuestionImage
import com.yanlisdefteri.data.queue.NewPhoto
import com.yanlisdefteri.data.settings.KeyCipher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancel
import org.junit.After
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.io.File
import java.time.Clock
import java.time.Instant
import java.time.ZoneId
import java.time.ZoneOffset
import java.util.UUID

class TestClock(
    var instant: Instant = Instant.parse("2026-12-20T09:00:00Z"),
) : Clock() {
    override fun getZone(): ZoneId = ZoneOffset.UTC

    override fun withZone(zone: ZoneId): Clock = this

    override fun instant(): Instant = instant

    fun advanceDays(days: Long) {
        instant = instant.plusSeconds(days * 24 * 60 * 60)
    }
}

class TestBoot(
    var elapsed: Long = 10_000,
    var count: Int = 1,
) : BootClock {
    override fun elapsedMillis(): Long = elapsed

    override fun bootCount(): Int = count
}

object ReversingCipher : KeyCipher {
    override fun encrypt(plain: String) = "enc:" + plain.reversed()

    override fun decrypt(encrypted: String) = encrypted.takeIf { it.startsWith("enc:") }?.removePrefix("enc:")?.reversed()
}

/** Ayrı veritabanı, klasör ve ayar dosyası olan bağımsız bir defter. */
class TestNotebook(
    root: File,
    val clock: TestClock = TestClock(),
) {
    val boot = TestBoot()
    private val scope = CoroutineScope(Dispatchers.IO + Job())
    val databaseName = "test-${UUID.randomUUID()}.db"
    val context: Context = ApplicationProvider.getApplicationContext()
    val database = AppDatabase.open(context, databaseName)
    val filesRoot = File(root, "files")
    val files = FileStore(filesRoot, File(root, "cache"))
    val preferences: DataStore<Preferences> =
        PreferenceDataStoreFactory.create(scope = scope) { File(root, "settings.preferences_pb") }
    val data = DataContainer(database, files, preferences, ReversingCipher, clock, boot)

    /** Uygulamanın yeniden açılışındaki başlangıç adımlarını koşturur. */
    fun reopen(): DataContainer = DataContainer(database, files, preferences, ReversingCipher, clock, boot)

    fun file(
        folder: StoreFolder,
        content: String = UUID.randomUUID().toString(),
    ): String = files.write(folder, "jpg") { it.write(content.toByteArray()) }

    fun exists(path: String): Boolean = files.file(path).exists()

    fun age(path: String) {
        assertTrue(files.file(path).setLastModified(clock.millis() - 2 * 60 * 60 * 1000))
    }

    fun oldFile(): String = file(StoreFolder.ORIGINALS).also { age(it) }

    fun newPhoto(replaces: String? = null) = NewPhoto(file(StoreFolder.ORIGINALS), PhotoSource.CAMERA, replacesPhotoId = replaces)

    fun image(hash: Byte = 1) =
        QuestionImage(
            recipe = EditRecipe(quarterTurns = 1, shadow = 40),
            imageFile = file(StoreFolder.QUESTIONS),
            thumbFile = file(StoreFolder.THUMBS),
            widthPx = 900,
            heightPx = 600,
            textHeightPx = 31.5,
            sourceDpi = 320,
            hasColor = true,
            lowQuality = false,
            contentHash = byteArrayOf(hash, 2, 3),
        )

    fun newQuestion(
        tags: AiTags = AiTags(),
        saved: Boolean = false,
        hash: Byte = 1,
    ) = NewQuestion(image(hash), tags, saved = saved)

    /** Bir fotoğrafı sıradan geçirip [count] soru üretir; soru kimliklerini döner. */
    suspend fun addQuestions(
        count: Int = 1,
        tags: AiTags = AiTags(),
        saved: Boolean = true,
    ): List<String> {
        data.photoQueue.enqueue(listOf(newPhoto()))
        val photo = checkNotNull(data.photoQueue.claimNext())
        return data.photoQueue.complete(photo.id, List(count) { newQuestion(tags, saved) })
    }

    suspend fun features(questionId: String): ByteArray =
        database
            .questions()
            .featuresOf(listOf(questionId))
            .single()
            .features

    fun sql(statement: String) = database.openHelper.writableDatabase.execSQL(statement)

    fun count(table: String): Int =
        database.openHelper.writableDatabase.query("SELECT COUNT(*) FROM $table").use {
            it.moveToFirst()
            it.getInt(0)
        }

    fun close() {
        scope.cancel()
        database.close()
    }
}

@RunWith(RobolectricTestRunner::class)
abstract class DataTest {
    @get:Rule
    val folder = TemporaryFolder()

    private val opened = mutableListOf<TestNotebook>()
    val notebook by lazy { open() }

    fun open(): TestNotebook = TestNotebook(folder.newFolder()).also { opened += it }

    @After
    fun closeNotebooks() = opened.forEach { it.close() }
}
