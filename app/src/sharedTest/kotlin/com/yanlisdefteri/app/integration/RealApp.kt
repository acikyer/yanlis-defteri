package com.yanlisdefteri.app.integration

import android.content.Intent
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isEnabled
import androidx.compose.ui.test.junit4.ComposeTestRule
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.platform.app.InstrumentationRegistry
import com.yanlisdefteri.app.AppContainer
import com.yanlisdefteri.app.MainActivity
import com.yanlisdefteri.app.YanlisDefteriApplication
import com.yanlisdefteri.app.testing.syntheticImage
import com.yanlisdefteri.core.edit.EditRecipe
import com.yanlisdefteri.core.model.Subject
import com.yanlisdefteri.data.db.PhotoSource
import com.yanlisdefteri.data.files.StoreFolder
import com.yanlisdefteri.data.question.AiTags
import com.yanlisdefteri.data.question.NewQuestion
import com.yanlisdefteri.data.question.QuestionImage
import com.yanlisdefteri.data.queue.NewPhoto

private const val WAIT_MILLIS = 15_000L

/** Gerçek uygulama kablolaması; yalnız saat değiştirilir. Etkinlik açılmadan önce kurulur. */
@Suppress("TooManyFunctions") // Ekran testlerinin ortak adımları tek yerde dursun.
class RealApp(
    private val compose: ComposeTestRule,
    val clock: MovableClock = MovableClock(),
) : AutoCloseable {
    val application: YanlisDefteriApplication = ApplicationProvider.getApplicationContext()
    val container = AppContainer(application, clock)
    private var scenario: ActivityScenario<MainActivity>? = null

    init {
        replace("container", container)
    }

    /** Kapsayıcının ya da uygulamanın tembel bir bağımlılığını açılıştan önce değiştirir. */
    fun <T : Any> override(
        property: String,
        value: T,
    ) = replace(property, value, container)

    private fun replace(
        property: String,
        value: Any,
        owner: Any = application,
    ) {
        val field = owner.javaClass.getDeclaredField("$property\$delegate")
        field.isAccessible = true
        field.set(owner, lazyOf(value))
    }

    /** Açık etkinliği kapatıp uygulamayı ana ekrandan yeniden açar. */
    fun launch() {
        open(Intent(application, MainActivity::class.java))
        await(hasContentDescription("Ayarlar"))
    }

    fun open(intent: Intent) {
        close()
        scenario = ActivityScenario.launch(intent)
    }

    fun onActivity(action: (MainActivity) -> Unit) {
        checkNotNull(scenario).onActivity { action(it) }
        compose.waitForIdle()
    }

    override fun close() {
        scenario?.close()
        scenario = null
    }

    fun back() = onActivity { it.onBackPressedDispatcher.onBackPressed() }

    fun await(matcher: SemanticsMatcher) =
        compose.waitUntil(WAIT_MILLIS) {
            InstrumentationRegistry.getInstrumentation().waitForIdleSync()
            compose.onAllNodes(matcher).fetchSemanticsNodes().isNotEmpty()
        }

    fun waitFor(text: String) = await(hasText(text))

    fun waitUntil(condition: () -> Boolean) =
        compose.waitUntil(WAIT_MILLIS) {
            InstrumentationRegistry.getInstrumentation().waitForIdleSync()
            condition()
        }

    fun click(text: String) = press(hasText(text))

    fun tap(description: String) = press(hasContentDescription(description, substring = true))

    private fun press(matcher: SemanticsMatcher) {
        // Ayarlar okunana kadar düğme pasiftir; pasifken basmak sessizce boşa gider.
        await(matcher and isEnabled())
        val node = compose.onAllNodes(matcher)[0]
        val scrollable = compose.onAllNodes(matcher and hasAnyAncestor(hasScrollAction())).fetchSemanticsNodes()
        if (scrollable.isNotEmpty()) node.performScrollTo()
        node.performClick()
    }

    fun openSettings() {
        tap("Ayarlar")
        waitFor("Yapay zekâ bağlantısı")
        // Alt yazılar gelmeden ekran yüklenmiş sayılmaz.
        await(hasText("Henüz yedek alınmadı") or hasText("Son yedek", substring = true))
    }
}

/** Gerçek kuyruktan geçirip [label] yazılı görseliyle deftere kaydeder. */
suspend fun AppContainer.addQuestion(
    label: String,
    topicId: String? = null,
    subject: Subject = Subject.MATH,
): String {
    fun image(folder: StoreFolder) =
        data.files.write(folder, "png") { output ->
            syntheticImage("$label ${folder.name}", 900, 600).inputStream().use { it.copyTo(output) }
        }
    data.photoQueue.enqueue(listOf(NewPhoto(image(StoreFolder.ORIGINALS), PhotoSource.CAMERA)))
    val photo = checkNotNull(data.photoQueue.claimNext())
    val question =
        QuestionImage(
            recipe = EditRecipe(),
            imageFile = image(StoreFolder.QUESTIONS),
            thumbFile = image(StoreFolder.THUMBS),
            widthPx = 900,
            heightPx = 600,
            textHeightPx = 30.0,
            sourceDpi = 300,
            hasColor = false,
            lowQuality = false,
            contentHash = label.toByteArray(),
        )
    val tags = AiTags(subject = subject, topicId = topicId)
    return data.photoQueue.complete(photo.id, listOf(NewQuestion(question, tags, saved = true))).single()
}
