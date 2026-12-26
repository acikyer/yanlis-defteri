package com.yanlisdefteri.core.ai

import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.add
import kotlinx.serialization.json.addJsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import kotlinx.serialization.json.putJsonObject
import okhttp3.Call
import okhttp3.Callback
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import java.io.IOException
import java.io.InterruptedIOException
import java.net.HttpURLConnection
import java.util.Base64
import java.util.concurrent.TimeUnit
import javax.net.ssl.SSLException
import kotlin.coroutines.resume

data class AiTimeouts(
    val connectMillis: Long = 15_000,
    val totalMillis: Long = 90_000,
)

internal data class ChatImage(
    val bytes: ByteArray,
    val mimeType: String,
    val detail: String,
)

/** OpenAI uyumlu /v1/chat/completions çağrısı; dönen değer modelin metin yanıtıdır. */
internal class ChatClient(
    private val settings: AiSettings,
    private val allowInsecureLocalhost: Boolean,
    timeouts: AiTimeouts,
) {
    private val http =
        OkHttpClient
            .Builder()
            .connectTimeout(timeouts.connectMillis, TimeUnit.MILLISECONDS)
            .readTimeout(timeouts.totalMillis, TimeUnit.MILLISECONDS)
            .writeTimeout(timeouts.totalMillis, TimeUnit.MILLISECONDS)
            .callTimeout(timeouts.totalMillis, TimeUnit.MILLISECONDS)
            // Yönlendirme, anahtarı ve fotoğrafı ayarlanmamış bir adrese taşıyabilir.
            .followRedirects(false)
            .followSslRedirects(false)
            .build()

    suspend fun complete(
        prompt: String,
        image: ChatImage,
    ): AiResult<String> {
        val request = request(prompt, image) ?: return AiResult.Failure(AiError.InvalidSettings)
        return execute(http.newCall(request))
    }

    private fun request(
        prompt: String,
        image: ChatImage,
    ): Request? {
        val key = settings.apiKey.trim()
        // OkHttp bozuk başlık değerini istisna metnine koyar; anahtar sızmasın diye önce süzülür.
        val usable = settings.model.isNotBlank() && key.all { it.code in PRINTABLE }
        val url = AiEndpoint.resolve(settings.baseUrl, allowInsecureLocalhost).takeIf { usable }
        return url?.let {
            val builder = Request.Builder().url(it).post(body(prompt, image).toString().toRequestBody(JSON))
            if (key.isNotEmpty()) builder.header("Authorization", "Bearer $key")
            builder.build()
        }
    }

    private fun body(
        prompt: String,
        image: ChatImage,
    ): JsonObject =
        buildJsonObject {
            put("model", settings.model.trim())
            put("stream", false)
            put("reasoning_effort", "low")
            putJsonArray("messages") {
                addJsonObject {
                    put("role", "user")
                    putJsonArray("content") {
                        addJsonObject {
                            put("type", "text")
                            put("text", prompt)
                        }
                        addJsonObject {
                            put("type", "image_url")
                            putJsonObject("image_url") {
                                val data = Base64.getEncoder().encodeToString(image.bytes)
                                put("url", "data:${image.mimeType};base64,$data")
                                put("detail", image.detail)
                            }
                        }
                    }
                }
            }
        }

    private suspend fun execute(call: Call): AiResult<String> =
        suspendCancellableCoroutine { continuation ->
            continuation.invokeOnCancellation { call.cancel() }
            call.enqueue(
                object : Callback {
                    override fun onFailure(
                        call: Call,
                        e: IOException,
                    ) {
                        continuation.resume(AiResult.Failure(errorFor(e)))
                    }

                    override fun onResponse(
                        call: Call,
                        response: Response,
                    ) {
                        val result =
                            try {
                                response.use(::read)
                            } catch (e: IOException) {
                                AiResult.Failure(errorFor(e))
                            }
                        continuation.resume(result)
                    }
                },
            )
        }

    private fun errorFor(e: IOException): AiError =
        when (e) {
            is InterruptedIOException -> AiError.Timeout
            is SSLException -> AiError.InsecureConnection
            else -> AiError.NoNetwork
        }

    private fun read(response: Response): AiResult<String> {
        if (!response.isSuccessful) return AiResult.Failure(errorFor(response.code))
        val source = response.body.source()
        val content = if (source.request(MAX_BODY_BYTES)) null else content(source.readUtf8())
        return if (content == null) AiResult.Failure(AiError.BadResponse) else AiResult.Success(content)
    }

    private fun errorFor(code: Int): AiError =
        when (code) {
            HttpURLConnection.HTTP_UNAUTHORIZED, HttpURLConnection.HTTP_FORBIDDEN -> AiError.Unauthorized
            HttpURLConnection.HTTP_NOT_FOUND -> AiError.NotFound
            HttpURLConnection.HTTP_CLIENT_TIMEOUT -> AiError.Timeout
            TOO_MANY_REQUESTS -> AiError.RateLimited
            in SERVER_ERRORS -> AiError.Server(code)
            else -> AiError.Rejected(code)
        }

    private fun content(body: String): String? {
        val choice =
            ModelJson
                .parse(body)
                ?.get("choices")
                .asArray()
                .firstOrNull()
                .asObject()
        val content = choice?.get("message").asObject()?.get("content")
        content.asText()?.let { return it }
        return content
            .asArray()
            .mapNotNull { it.asObject()?.get("text").asText() }
            .joinToString("\n")
            .takeIf { it.isNotEmpty() }
    }

    private companion object {
        val JSON = "application/json; charset=utf-8".toMediaType()
        val PRINTABLE = 0x21..0x7E
        const val MAX_BODY_BYTES = 2L * 1024 * 1024
        const val TOO_MANY_REQUESTS = 429
        val SERVER_ERRORS = 500..599
    }
}
