package com.yanlisdefteri.app.testing.ai

import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

/** Sahte sunucunun kendi testleri için en küçük istemci. */
class FakeAiClient(
    private val server: FakeAiServer,
) {
    fun call(
        path: String = "/chat/completions",
        body: String? = CHAT_BODY,
        readTimeout: Int = 5_000,
    ): Pair<Int, String> {
        val connection = URL(server.baseUrl + path).openConnection() as HttpURLConnection
        connection.readTimeout = readTimeout
        connection.setRequestProperty("Authorization", "Bearer ${FakeAiServer.KEY}")
        if (body != null) {
            connection.doOutput = true
            connection.setRequestProperty("Content-Type", "application/json")
            connection.outputStream.use { it.write(body.toByteArray()) }
        }
        val code = connection.responseCode
        val stream = if (code < 400) connection.inputStream else connection.errorStream
        return code to stream.bufferedReader().use { it.readText() }
    }

    /** Başarılı yanıttaki asistan metni. */
    fun answer(): String =
        JSONObject(call().second)
            .getJSONArray("choices")
            .getJSONObject(0)
            .getJSONObject("message")
            .getString("content")

    private companion object {
        const val CHAT_BODY =
            """{"model":"test-model","messages":[{"role":"system","content":"x"},{"role":"user","content":[
            {"type":"text","text":"y"},{"type":"image_url","image_url":{"url":"data:image/jpeg;base64,AA"}},
            {"type":"image_url","image_url":{"url":"data:image/jpeg;base64,BB"}}]}]}"""
    }
}
