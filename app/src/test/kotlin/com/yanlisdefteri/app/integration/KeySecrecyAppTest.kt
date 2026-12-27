package com.yanlisdefteri.app.integration

import android.app.Activity
import android.app.Instrumentation
import android.content.Intent
import android.net.Uri
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextReplacement
import androidx.test.espresso.intent.Intents
import androidx.test.espresso.intent.Intents.intending
import androidx.test.espresso.intent.matcher.IntentMatchers.hasAction
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.yanlisdefteri.app.testing.Covers
import com.yanlisdefteri.app.testing.ai.FakeAiServer
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.shadows.ShadowLog
import java.io.File

private const val SECRET = "gizli-uydurma-anahtar-7391"

@RunWith(AndroidJUnit4::class)
class KeySecrecyAppTest {
    @get:Rule(order = 0)
    val keyStore = FakeAndroidKeyStore()

    @get:Rule(order = 1)
    val compose = createEmptyComposeRule()

    private val app by lazy { RealApp(compose) }

    @Before
    fun setUp() = Intents.init()

    @After
    fun tearDown() {
        Intents.release()
        app.close()
    }

    private fun field(label: String) = compose.onNode(hasSetTextAction() and hasText(label))

    private fun type(
        label: String,
        value: String,
    ) {
        // Alan, bağlantı bilgileri okunana kadar yazı kabul etmez.
        app.await(hasSetTextAction() and hasText(label))
        field(label).performScrollTo().performClick()
        field(label).performTextReplacement(value)
    }

    private fun assertKeyNotReadable() {
        val visible =
            compose
                .onAllNodes(SemanticsMatcher("her öğe") { true }, useUnmergedTree = true)
                .fetchSemanticsNodes()
                .flatMap { node ->
                    node.config.getOrNull(SemanticsProperties.Text).orEmpty() +
                        listOfNotNull(node.config.getOrNull(SemanticsProperties.EditableText))
                }
        assertTrue(visible.isNotEmpty())
        assertFalse(visible.any { SECRET in it.text })
    }

    @Test
    @Covers("AYR-03")
    fun typedKeyIsHiddenKeptAndStaysOutOfLogsAndBackups() {
        val file = File(app.application.cacheDir, "yedek.zip")
        val result = Instrumentation.ActivityResult(Activity.RESULT_OK, Intent().setData(Uri.fromFile(file)))
        intending(hasAction(Intent.ACTION_CREATE_DOCUMENT)).respondWith(result)
        FakeAiServer().use { server ->
            app.launch()
            app.openSettings()
            type("API adresi", server.baseUrl)
            type("API anahtarı", SECRET)
            type("Model", FakeAiServer.MODEL)
            assertKeyNotReadable()
            field("API anahtarı").assert(SemanticsMatcher.keyIsDefined(SemanticsProperties.Password))
            // Anahtar gerçekten kullanılsın ki günlüğe düşebileceği yollar da çalışsın.
            app.click("Dene")
            app.waitFor("Bağlantı çalışıyor")
            assertEquals("Bearer $SECRET", server.requests.single().authorization)
            app.tap("Geri")
            app.launch()
            app.openSettings()
            app.await(hasSetTextAction() and hasText(FakeAiServer.MODEL))
            assertKeyNotReadable()
            assertEquals(
                SECRET,
                runBlocking {
                    app.container.data.settings
                        .aiSettings()
                }?.apiKey,
            )

            app.click("Yedek al")
            app.waitFor("Yedek alındı")
        }
        val entries = unzip(file.readBytes())
        assertTrue("settings.json" in entries)
        entries.forEach { (name, bytes) ->
            assertFalse(name, SECRET in name || SECRET in String(bytes, Charsets.ISO_8859_1))
        }
        val log = ShadowLog.getLogs()
        assertFalse(log.any { SECRET in it.msg.orEmpty() || SECRET in it.throwable?.stackTraceToString().orEmpty() })
    }
}
