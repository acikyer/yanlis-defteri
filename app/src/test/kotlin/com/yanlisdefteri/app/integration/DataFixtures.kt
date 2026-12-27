package com.yanlisdefteri.app.integration

import android.content.Context
import android.os.Looper
import com.yanlisdefteri.core.edit.EditRecipe
import com.yanlisdefteri.core.model.Subject
import com.yanlisdefteri.data.DataContainer
import com.yanlisdefteri.data.db.PhotoSource
import com.yanlisdefteri.data.files.StoreFolder
import com.yanlisdefteri.data.question.AiTags
import com.yanlisdefteri.data.question.NewQuestion
import com.yanlisdefteri.data.question.QuestionImage
import com.yanlisdefteri.data.queue.NewPhoto
import org.junit.Assert.fail
import org.junit.rules.ExternalResource
import org.robolectric.Shadows.shadowOf
import java.io.InputStream
import java.io.OutputStream
import java.security.Key
import java.security.KeyStoreSpi
import java.security.Provider
import java.security.Security
import java.security.cert.Certificate
import java.time.Clock
import java.time.Instant
import java.time.ZoneId
import java.time.ZoneOffset
import java.util.Collections
import java.util.Date
import javax.crypto.spec.SecretKeySpec

class MovableClock(
    var instant: Instant = Instant.parse("2026-12-23T09:00:00Z"),
) : Clock() {
    override fun getZone(): ZoneId = ZoneOffset.UTC

    override fun withZone(zone: ZoneId): Clock = this

    override fun instant(): Instant = instant

    fun moveTo(day: String) {
        instant = Instant.parse("${day}T09:00:00Z")
    }
}

/** Robolectric'te Keystore yok; gerçek DataContainer anahtarı şifreleyebilsin diye sabit anahtarlı sağlayıcı. */
class FakeAndroidKeyStore : ExternalResource() {
    override fun before() {
        Security.addProvider(FakeProvider())
    }

    override fun after() {
        Security.removeProvider(NAME)
    }

    private class FakeProvider : Provider(NAME, 1.0, "test") {
        init {
            putService(
                object : Service(this, "KeyStore", NAME, FakeSpi::class.java.name, null, null) {
                    override fun newInstance(constructorParameter: Any?): Any = FakeSpi()
                },
            )
        }
    }

    private class FakeSpi : KeyStoreSpi() {
        override fun engineGetKey(
            alias: String?,
            password: CharArray?,
        ): Key = SecretKeySpec(ByteArray(KEY_BYTES) { it.toByte() }, "AES")

        override fun engineLoad(
            stream: InputStream?,
            password: CharArray?,
        ) = Unit

        override fun engineStore(
            stream: OutputStream?,
            password: CharArray?,
        ) = Unit

        override fun engineGetCertificateChain(alias: String?): Array<Certificate> = emptyArray()

        override fun engineGetCertificate(alias: String?): Certificate? = null

        override fun engineGetCreationDate(alias: String?): Date = Date(0)

        override fun engineSetKeyEntry(
            alias: String?,
            key: Key?,
            password: CharArray?,
            chain: Array<out Certificate>?,
        ) = Unit

        override fun engineSetKeyEntry(
            alias: String?,
            key: ByteArray?,
            chain: Array<out Certificate>?,
        ) = Unit

        override fun engineSetCertificateEntry(
            alias: String?,
            cert: Certificate?,
        ) = Unit

        override fun engineDeleteEntry(alias: String?) = Unit

        override fun engineAliases() = Collections.enumeration(emptyList<String>())

        override fun engineContainsAlias(alias: String?): Boolean = true

        override fun engineSize(): Int = 1

        override fun engineIsKeyEntry(alias: String?): Boolean = true

        override fun engineIsCertificateEntry(alias: String?): Boolean = false

        override fun engineGetCertificateAlias(cert: Certificate?): String? = null
    }

    private companion object {
        const val NAME = "AndroidKeyStore"
        const val KEY_BYTES = 32
    }
}

fun testData(
    context: Context,
    clock: Clock,
): DataContainer = DataContainer.create(context, clock)

/** Gerçek kuyruktan geçirip deftere kayıtlı bir soru ekler. */
suspend fun DataContainer.addQuestion(topicId: String? = null): String {
    fun file(folder: StoreFolder) = files.write(folder, "jpg") { it.write(folder.name.toByteArray()) }
    photoQueue.enqueue(listOf(NewPhoto(file(StoreFolder.ORIGINALS), PhotoSource.CAMERA)))
    val photo = checkNotNull(photoQueue.claimNext())
    val image =
        QuestionImage(
            recipe = EditRecipe(),
            imageFile = file(StoreFolder.QUESTIONS),
            thumbFile = file(StoreFolder.THUMBS),
            widthPx = 800,
            heightPx = 600,
            textHeightPx = 20.0,
            sourceDpi = 200,
            hasColor = false,
            lowQuality = false,
            contentHash = byteArrayOf(1, 2, 3),
        )
    val tags = AiTags(subject = Subject.MATH, topicId = topicId)
    return photoQueue.complete(photo.id, listOf(NewQuestion(image, tags, saved = true))).single()
}

/** Ana iş parçacığını işleterek gerçek iş parçacıklarındaki sonucu bekler. */
fun awaitTrue(condition: () -> Boolean) {
    val deadline = System.currentTimeMillis() + WAIT_MILLIS
    while (System.currentTimeMillis() < deadline) {
        shadowOf(Looper.getMainLooper()).idle()
        if (condition()) return
        Thread.sleep(STEP_MILLIS)
    }
    fail("Beklenen durum oluşmadı")
}

private const val WAIT_MILLIS = 10_000L
private const val STEP_MILLIS = 10L
