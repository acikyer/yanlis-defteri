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
import org.robolectric.Shadows.shadowOf
import java.time.Clock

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
