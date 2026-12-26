package com.yanlisdefteri.app.testing.ai

import mockwebserver3.Dispatcher
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import mockwebserver3.RecordedRequest
import mockwebserver3.SocketEffect
import org.json.JSONArray
import org.json.JSONObject
import java.net.InetAddress
import java.util.concurrent.ConcurrentLinkedQueue
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.TimeUnit

enum class AiMode {
    OK,
    FENCED,
    MALFORMED,
    UNAUTHORIZED,
    RATE_LIMITED,
    SERVER_ERROR,
    DELAYED,
    DISCONNECT,
    OUT_OF_RANGE,
}

data class AiReply(
    val mode: AiMode = AiMode.OK,
    val answer: String = FakeAiAnswer.build(),
    val delayMillis: Long = 5_000,
)

data class AiRequest(
    val path: String,
    val authorization: String?,
    val model: String?,
    val imageCount: Int,
    val body: String,
)

/** OpenAI uyumlu sahte sunucu; sıradaki yanıtlar biterse [fallback] verilir. */
class FakeAiServer(
    var fallback: AiReply = AiReply(),
) : AutoCloseable {
    private val server = MockWebServer()
    private val script = ConcurrentLinkedQueue<AiReply>()
    private val recorded = CopyOnWriteArrayList<AiRequest>()
    private val misuses = CopyOnWriteArrayList<String>()

    val requests: List<AiRequest> get() = recorded
    val baseUrl: String get() = "http://$HOST:${server.port}/v1"

    init {
        server.dispatcher =
            object : Dispatcher() {
                override fun dispatch(request: RecordedRequest): MockResponse = respond(request)
            }
        server.start(InetAddress.getByName(HOST), 0)
    }

    fun enqueue(vararg replies: AiReply) {
        script.addAll(replies)
    }

    /** Sıraya anlamsız bir kip konmuşsa test burada düşer. */
    override fun close() {
        server.close()
        check(misuses.isEmpty()) { misuses.joinToString("\n") }
    }

    private fun respond(request: RecordedRequest): MockResponse {
        val path = request.url.encodedPath
        val body = request.body?.utf8().orEmpty()
        val json = if (body.isEmpty()) null else JSONObject(body)
        val model = json?.optString("model")?.takeIf { it.isNotEmpty() }
        recorded += AiRequest(path, request.headers["Authorization"], model, imageCount(json), body)
        val isChat = request.method == "POST" && path == "/v1/chat/completions"
        val isModels = request.method == "GET" && path == "/v1/models"
        if (!isChat && !isModels) return json(404, error("yok"))
        val reply = script.poll() ?: fallback
        return answer(reply, if (isModels) null else model ?: MODEL)
    }

    /** [chatModel] null ise istek model listesidir. */
    private fun answer(
        reply: AiReply,
        chatModel: String?,
    ): MockResponse =
        when (reply.mode) {
            AiMode.UNAUTHORIZED -> json(401, error("anahtar geçersiz"))
            AiMode.RATE_LIMITED -> json(429, error("çok istek"))
            AiMode.SERVER_ERROR -> json(500, error("sunucu hatası"))
            else ->
                when {
                    chatModel != null -> success(reply, completion(content(reply), chatModel))
                    reply.mode == AiMode.FENCED || reply.mode == AiMode.OUT_OF_RANGE -> rejected(reply.mode)
                    else -> success(reply, models(reply))
                }
        }

    private fun rejected(mode: AiMode): MockResponse {
        misuses += "$mode kipinin model listesinde anlamı yok"
        return json(500, error(misuses.last()))
    }

    private fun success(
        reply: AiReply,
        body: String,
    ): MockResponse {
        val response = MockResponse.Builder().addHeader("Content-Type", "application/json").body(body)
        if (reply.mode == AiMode.DELAYED) response.headersDelay(reply.delayMillis, TimeUnit.MILLISECONDS)
        if (reply.mode == AiMode.DISCONNECT) response.onResponseStart(SocketEffect.CloseSocket())
        return response.build()
    }

    private fun content(reply: AiReply): String =
        when (reply.mode) {
            AiMode.FENCED -> "İşte sonuç:\n```json\n${reply.answer}\n```\nBaşka bir isteğin var mı?"
            AiMode.MALFORMED -> truncate(reply.answer)
            AiMode.OUT_OF_RANGE -> FakeAiAnswer.outOfRange()
            else -> reply.answer
        }

    private fun completion(
        content: String,
        model: String,
    ): String {
        val message = JSONObject().put("role", "assistant").put("content", content)
        val choice = JSONObject().put("index", 0).put("message", message).put("finish_reason", "stop")
        return JSONObject()
            .put("id", "chatcmpl-test")
            .put("object", "chat.completion")
            .put("model", model)
            .put("choices", JSONArray().put(choice))
            .toString()
    }

    private fun models(reply: AiReply): String {
        val list =
            JSONObject()
                .put("object", "list")
                .put("data", JSONArray().put(JSONObject().put("id", MODEL).put("object", "model")))
                .toString()
        return if (reply.mode == AiMode.MALFORMED) truncate(list) else list
    }

    private fun json(
        code: Int,
        body: String,
    ): MockResponse =
        MockResponse
            .Builder()
            .code(code)
            .addHeader("Content-Type", "application/json")
            .body(body)
            .build()

    companion object {
        const val HOST = "127.0.0.1"
        const val KEY = "test-anahtari"
        const val MODEL = "test-model"
    }
}

private fun truncate(text: String) = text.dropLast(text.length / 2)

private fun imageCount(json: JSONObject?): Int {
    val messages = json?.optJSONArray("messages") ?: return 0
    return (0 until messages.length()).sumOf { index ->
        val parts = messages.getJSONObject(index).optJSONArray("content")
        if (parts == null) 0 else (0 until parts.length()).count { parts.getJSONObject(it).optString("type") == "image_url" }
    }
}

private fun error(message: String) = JSONObject().put("error", JSONObject().put("message", message)).toString()
