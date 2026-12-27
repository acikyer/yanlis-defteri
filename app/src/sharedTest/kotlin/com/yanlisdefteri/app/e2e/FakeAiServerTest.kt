package com.yanlisdefteri.app.e2e

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.yanlisdefteri.app.testing.ai.AiMode
import com.yanlisdefteri.app.testing.ai.AiReply
import com.yanlisdefteri.app.testing.ai.FakeAiClient
import com.yanlisdefteri.app.testing.ai.FakeAiServer
import org.json.JSONException
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test
import org.junit.runner.RunWith
import java.io.IOException
import java.net.SocketTimeoutException
import java.util.concurrent.CountDownLatch

@RunWith(AndroidJUnit4::class)
class FakeAiServerTest {
    private val server = FakeAiServer()
    private val client = FakeAiClient(server)

    @After
    fun close() = server.close()

    @Test
    fun okAnswerFollowsTheProtocolAndRequestIsRecorded() {
        val (code, body) = client.call()

        assertEquals(200, code)
        val choice = JSONObject(body).getJSONArray("choices").getJSONObject(0)
        val question = JSONObject(choice.getJSONObject("message").getString("content")).getJSONArray("sorular").getJSONObject(0)
        assertEquals("Üçgenler", question.getString("konu"))
        val request = server.requests.single()
        assertEquals("/v1/chat/completions", request.path)
        assertEquals("Bearer test-anahtari", request.authorization)
        assertEquals("test-model", request.model)
        assertEquals(2, request.imageCount)
    }

    @Test
    fun modelsEndpointListsTheTestModel() {
        val (code, body) = client.call("/models", body = null)

        assertEquals(200, code)
        assertEquals("test-model", JSONObject(body).getJSONArray("data").getJSONObject(0).getString("id"))
    }

    @Test
    fun malformedModeAlsoCorruptsTheModelList() {
        server.enqueue(AiReply(AiMode.MALFORMED))

        val (code, body) = client.call("/models", body = null)

        assertEquals(200, code)
        assertThrows(JSONException::class.java) { JSONObject(body) }
    }

    @Test
    fun contentOnlyModeOnTheModelListFailsLoudly() {
        val other = FakeAiServer(AiReply(AiMode.FENCED))

        assertEquals(500, FakeAiClient(other).call("/models", body = null).first)
        assertThrows(IllegalStateException::class.java) { other.close() }
    }

    @Test
    fun scriptedRepliesComeInOrderThenFallback() {
        server.enqueue(AiReply(AiMode.UNAUTHORIZED), AiReply(AiMode.RATE_LIMITED), AiReply(AiMode.SERVER_ERROR))

        assertEquals(listOf(401, 429, 500, 200), List(4) { client.call().first })
    }

    @Test
    fun delayedReplyTimesOutAShortClient() {
        server.enqueue(AiReply(AiMode.DELAYED, delayMillis = 2_000))

        assertThrows(SocketTimeoutException::class.java) { client.call(readTimeout = 200) }
    }

    @Test
    fun heldReplyComesOnlyAfterRelease() {
        server.held = CountDownLatch(1)
        assertThrows(SocketTimeoutException::class.java) { client.call(readTimeout = 200) }
        assertEquals(1, server.requests.size)

        server.held?.countDown()

        assertEquals(200, client.call().first)
    }

    @Test
    fun droppedConnectionFailsTheCall() {
        server.fallback = AiReply(AiMode.DISCONNECT)

        assertThrows(IOException::class.java) { client.call() }
    }

    @Test
    fun unknownPathIsNotFound() {
        assertEquals(404, client.call("/baska").first)
    }
}
