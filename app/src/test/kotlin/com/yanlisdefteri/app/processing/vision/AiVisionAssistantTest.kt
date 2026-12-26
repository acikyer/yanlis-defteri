package com.yanlisdefteri.app.processing.vision

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.yanlisdefteri.app.processing.Harness
import com.yanlisdefteri.app.processing.VisionOutcome
import com.yanlisdefteri.core.ai.AiError
import com.yanlisdefteri.core.ai.AiTimeouts
import com.yanlisdefteri.core.curriculum.CurriculumParser
import com.yanlisdefteri.data.files.StoreFolder
import kotlinx.coroutines.runBlocking
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import mockwebserver3.SocketEffect
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotSame
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

private const val ANALYSIS =
    """{"sorular":[{"ana":true,"kutu":[0,0,1000,500],"ders":"Matematik","konu":"Üslü İfadeler","emin":90}],""" +
        """"komutlar":{},"tekrar_cek":false}"""

@RunWith(AndroidJUnit4::class)
class AiVisionAssistantTest {
    private val harness = Harness()
    private val settings = harness.data.settings
    private val server = MockWebServer()
    private var builds = 0
    private val source = CurriculumSource(settings, harness.data.files)
    private val assistant =
        AiVisionAssistant(
            settings,
            {
                builds++
                source.current()
            },
            allowInsecureLocalhost = true,
            timeouts = AiTimeouts(connectMillis = 2_000, totalMillis = 2_000),
        )

    @Before
    fun start() {
        server.start()
    }

    @After
    fun stop() {
        server.close()
    }

    private suspend fun connect(model: String = "deneme-modeli") {
        settings.setConnection("http://127.0.0.1:${server.port}", model)
    }

    private fun answer(content: String) =
        MockResponse
            .Builder()
            .body("""{"choices":[{"message":{"content":${JSONObject.quote(content)}}}]}""")
            .build()

    @Test
    fun missingSettingsAreNotConfigured() =
        runBlocking<Unit> {
            assertEquals(VisionOutcome.NotConfigured, assistant.analyze(byteArrayOf(1)))
            assertEquals(VisionOutcome.NotConfigured, assistant.check(byteArrayOf(1)))
            assertEquals(0, server.requestCount)
        }

    @Test
    fun analysisAndCheckAreParsedAgainstTheBundledList() =
        runBlocking<Unit> {
            connect()
            server.enqueue(answer(ANALYSIS))
            server.enqueue(answer("""{"tamam":true}"""))

            val analysis = assistant.analyze(byteArrayOf(1)) as VisionOutcome.Success
            val check = assistant.check(byteArrayOf(1)) as VisionOutcome.Success

            assertEquals(
                "mat.uslu-ifadeler",
                analysis.value.questions
                    .single()
                    .topicId,
            )
            assertTrue(check.value.ok)
        }

    @Test
    fun failuresMapToOutcomes() =
        runBlocking<Unit> {
            connect()
            val expected =
                mapOf(
                    429 to VisionOutcome.Temporary,
                    500 to VisionOutcome.Temporary,
                    401 to VisionOutcome.Rejected,
                    404 to VisionOutcome.Rejected,
                    400 to VisionOutcome.Refused,
                )
            expected.forEach { (code, outcome) ->
                // 400'de istemci isteği bir kez sadeleştirip yineler.
                repeat(if (code == 400) 2 else 1) { server.enqueue(MockResponse.Builder().code(code).build()) }

                assertEquals("$code", outcome, assistant.analyze(byteArrayOf(1)))
            }
            server.enqueue(answer("anlamsız"))
            assertEquals(VisionOutcome.Unreadable, assistant.analyze(byteArrayOf(1)))
            server.enqueue(MockResponse.Builder().onResponseStart(SocketEffect.Stall).build())
            assertEquals(VisionOutcome.Temporary, assistant.analyze(byteArrayOf(1)))
            server.close()
            assertEquals(VisionOutcome.Offline, assistant.analyze(byteArrayOf(1)))
        }

    @Test
    fun remainingErrorsMapToOutcomes() {
        assertEquals(VisionOutcome.Offline, AiError.NoNetwork.toOutcome())
        assertEquals(VisionOutcome.Temporary, AiError.Timeout.toOutcome())
        listOf(AiError.InsecureConnection, AiError.InvalidSettings, AiError.NoVision)
            .forEach { assertEquals(VisionOutcome.Rejected, it.toOutcome()) }
        assertEquals(VisionOutcome.Refused, AiError.Rejected(413).toOutcome())
    }

    @Test
    fun clientIsRebuiltOnlyWhenSettingsChange() =
        runBlocking<Unit> {
            connect("bir")
            repeat(2) { server.enqueue(answer(ANALYSIS)) }
            assistant.analyze(byteArrayOf(1))
            assistant.analyze(byteArrayOf(1))
            connect("iki")
            server.enqueue(answer(ANALYSIS))
            assistant.analyze(byteArrayOf(1))

            val models = List(3) { JSONObject(checkNotNull(server.takeRequest().body).utf8()).getString("model") }
            assertEquals(listOf("bir", "bir", "iki"), models)
        }

    @Test
    fun uploadedCurriculumIsUsedAndCachedAndBrokenOneFallsBack() =
        runBlocking<Unit> {
            val bundled = source.current()
            assertEquals(CurriculumParser.bundled(), bundled)
            assertSame(bundled, source.current())

            val json =
                """{"version":2,"subjects":[{"id":"MATH","units":[{"id":"u","name":"Ü",""" +
                    """"topics":[{"id":"ozel","name":"Özel"}]}]}]}"""
            val path = harness.data.files.write(StoreFolder.CURRICULUM, "json") { it.write(json.toByteArray()) }
            settings.updatePreferences { it.copy(curriculumFile = path) }
            val own = source.current()
            assertEquals(2, own.version)
            assertSame(own, source.current())
            assertNotSame(bundled, own)

            listOf("curriculum/yok.json", "../disari").forEach { broken ->
                settings.updatePreferences { it.copy(curriculumFile = broken) }
                assertEquals(CurriculumParser.bundled(), source.current())
            }
        }
}
