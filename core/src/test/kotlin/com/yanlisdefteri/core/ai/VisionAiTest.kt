package com.yanlisdefteri.core.ai

import com.yanlisdefteri.core.curriculum.CurriculumParser
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.util.concurrent.TimeUnit

class VisionAiTest {
    private val server = MockWebServer()
    private val curriculum = CurriculumParser.bundled()

    @Before
    fun start() = server.start()

    @After
    fun stop() = server.close()

    private fun ai(
        url: String = server.url("/").toString(),
        key: String = "gizli-anahtar",
        model: String = "model-x",
        timeouts: AiTimeouts = AiTimeouts(),
    ) = VisionAi(AiSettings(url, key, model), curriculum, allowInsecureLocalhost = true, timeouts = timeouts)

    private fun reply(content: String): String {
        val text = JsonPrimitive(content)
        return """{"choices":[{"message":{"role":"assistant","content":$text}}]}"""
    }

    private fun enqueue(
        code: Int = 200,
        body: String = reply("""{"sorular":[]}"""),
    ) = server.enqueue(
        MockResponse
            .Builder()
            .code(code)
            .body(body)
            .build(),
    )

    private fun error(result: AiResult<*>) = (result as AiResult.Failure).error

    @Test
    fun sendsAnOpenAiCompatibleRequest() =
        runBlocking {
            enqueue()
            val result = ai().analyze(byteArrayOf(1, 2, 3))
            assertTrue(result is AiResult.Success)
            val request = server.takeRequest()
            assertEquals("/v1/chat/completions", request.url.encodedPath)
            assertEquals("POST", request.method)
            assertEquals("Bearer gizli-anahtar", request.headers["Authorization"])
            val body = Json.parseToJsonElement(requireNotNull(request.body).utf8()).jsonObject
            assertEquals("model-x", body.getValue("model").jsonPrimitive.content)
            assertEquals("low", body.getValue("reasoning_effort").jsonPrimitive.content)
            assertEquals("false", body.getValue("stream").jsonPrimitive.content)
            val parts =
                body
                    .getValue("messages")
                    .jsonArray
                    .single()
                    .jsonObject
                    .getValue("content")
                    .jsonArray
            val prompt =
                parts[0]
                    .jsonObject
                    .getValue("text")
                    .jsonPrimitive.content
            curriculum.subjects.flatMap { it.topics }.forEach { assertTrue(it.name, prompt.contains(it.name)) }
            assertTrue(prompt.contains("\"tip\"") && prompt.contains("\"zorluk\""))
            val image = parts[1].jsonObject.getValue("image_url").jsonObject
            assertEquals("data:image/jpeg;base64,AQID", image.getValue("url").jsonPrimitive.content)
        }

    @Test
    fun blankKeySendsNoAuthorization() =
        runBlocking {
            enqueue()
            ai(key = " ").analyze(byteArrayOf(1))
            assertNull(server.takeRequest().headers["Authorization"])
        }

    @Test
    fun checkAsksAboutTheCorrectedImage() =
        runBlocking {
            enqueue(body = reply("""{"tamam":true}"""))
            val result = ai().check(byteArrayOf(1))
            assertEquals(AiResult.Success(CorrectionCheck(true, EditCommands())), result)
            assertTrue(requireNotNull(server.takeRequest().body).utf8().contains("tamam"))
        }

    @Test
    fun acceptsContentGivenAsParts() =
        runBlocking {
            enqueue(body = """{"choices":[{"message":{"content":[{"type":"text","text":"{\"tamam\":true}"}]}}]}""")
            assertTrue(ai().check(byteArrayOf(1)) is AiResult.Success)
        }

    @Test
    fun mapsStatusCodes() =
        runBlocking {
            val expected =
                mapOf(
                    401 to AiError.Unauthorized,
                    403 to AiError.Unauthorized,
                    404 to AiError.NotFound,
                    408 to AiError.Timeout,
                    429 to AiError.RateLimited,
                    500 to AiError.Server(500),
                    503 to AiError.Server(503),
                    400 to AiError.Rejected(400),
                    302 to AiError.Rejected(302),
                )
            expected.forEach { (code, error) ->
                // OkHttp 408 yanıtını bir kez kendisi yeniden dener.
                repeat(if (code == 408) 2 else 1) { enqueue(code, "gizli-anahtar ${server.url("/")}") }
                val actual = error(ai().analyze(byteArrayOf(1)))
                assertEquals(error, actual)
                assertFalse(actual.userMessage.contains("gizli-anahtar"))
                assertFalse(actual.userMessage.contains(server.hostName))
            }
        }

    @Test
    fun brokenBodiesAreBadResponses() =
        runBlocking {
            val huge = reply("x".repeat(3_000_000))
            val bodies = listOf("", "<html>", "{}", """{"choices":[]}""", reply("sonuç yok"), huge)
            bodies.forEach {
                enqueue(body = it)
                assertEquals(AiError.BadResponse, error(ai().analyze(byteArrayOf(1))))
            }
        }

    @Test
    fun totalTimeoutIsReported() =
        runBlocking {
            server.enqueue(
                MockResponse
                    .Builder()
                    .body("x")
                    .headersDelay(3, TimeUnit.SECONDS)
                    .build(),
            )
            val result = ai(timeouts = AiTimeouts(totalMillis = 300)).analyze(byteArrayOf(1))
            assertEquals(AiError.Timeout, error(result))
        }

    @Test
    fun defaultTimeoutsFollowTheSpec() {
        assertEquals(AiTimeouts(15_000, 90_000), AiTimeouts())
    }

    @Test
    fun unreachableServerMeansNoNetwork() =
        runBlocking {
            val url = server.url("/").toString()
            server.close()
            assertEquals(AiError.NoNetwork, error(ai(url = url).analyze(byteArrayOf(1))))
        }

    @Test
    fun cancellingStopsTheCall() =
        runBlocking {
            server.enqueue(
                MockResponse
                    .Builder()
                    .body("x")
                    .headersDelay(20, TimeUnit.SECONDS)
                    .build(),
            )
            var finished = false
            val job =
                launch {
                    ai().analyze(byteArrayOf(1))
                    finished = true
                }
            kotlinx.coroutines.delay(300)
            withTimeout(2_000) { job.cancelAndJoin() }
            assertFalse(finished)
            assertTrue(job.isCancelled)
        }

    @Test
    fun badSettingsNeverReachTheNetwork() =
        runBlocking {
            val clients =
                listOf(
                    ai(url = ""),
                    ai(url = "http://example.com"),
                    ai(url = "https://exa mple"),
                    ai(url = "ftp://example.com"),
                    ai(model = " "),
                    ai(key = "a\nb"),
                    ai(key = "anahtarş"),
                    VisionAi(AiSettings(server.url("/").toString(), "k", "m"), curriculum),
                )
            clients.forEach { assertEquals(AiError.InvalidSettings, error(it.analyze(byteArrayOf(1)))) }
            assertEquals(0, server.requestCount)
        }

    @Test
    fun settingsAndErrorsHideSecrets() {
        val settings = AiSettings("https://ornek.invalid", "gizli-anahtar", "m")
        assertEquals("AiSettings(gizli)", settings.toString())
    }

    @Test
    fun endpointVariationsResolveToOnePath() {
        fun resolve(url: String) = AiEndpoint.resolve(url, false)?.toString()
        val expected = "https://ornek.invalid/v1/chat/completions"
        listOf(
            "https://ornek.invalid",
            "https://ornek.invalid/",
            "https://ornek.invalid/v1",
            " https://ornek.invalid/v1/ ",
            "https://ornek.invalid//v1//",
            "https://ornek.invalid/v1/chat/completions",
            "https://ornek.invalid/chat/completions",
            "https://ornek.invalid/v1?x=1#y",
            "ornek.invalid",
        ).forEach { assertEquals(it, expected, resolve(it)) }
        assertEquals("https://ornek.invalid/openai/v1/chat/completions", resolve("https://ornek.invalid/openai"))
        assertNull(resolve("http://ornek.invalid"))
        assertNull(resolve("http://localhost:1"))
        assertNull(resolve("https://u:p@ornek.invalid"))
        assertNull(AiEndpoint.resolve("http://ornek.invalid", true))
    }

    @Test
    fun connectionTestSendsASmallImageAndChecksTheAnswer() =
        runBlocking {
            enqueue(body = reply("Kırmızı."))
            assertEquals(AiResult.Success(Unit), ai().testConnection())
            val body = requireNotNull(server.takeRequest().body).utf8()
            assertTrue(body.contains("data:image/png;base64,iVBOR") && body.contains("\"detail\":\"low\""))
            assertTrue(body.length < 2_000)
            enqueue(body = reply("RED"))
            assertEquals(AiResult.Success(Unit), ai().testConnection())
            enqueue(body = reply("I am bored, no image was delivered."))
            assertEquals(AiError.NoVision, error(ai().testConnection()))
            enqueue(401)
            assertEquals(AiError.Unauthorized, error(ai().testConnection()))
        }
}
