package com.yanlisdefteri.app.testing.ai

import org.json.JSONArray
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

    /** Başarılı yanıttaki asistan metni; [prompt] verilirse istek o yönergeyi taşır. */
    fun answer(prompt: String? = null): String =
        JSONObject(call(body = prompt?.let(::promptBody) ?: CHAT_BODY).second)
            .getJSONArray("choices")
            .getJSONObject(0)
            .getJSONObject("message")
            .getString("content")

    private fun promptBody(prompt: String): String {
        val text = JSONObject().put("type", "text").put("text", prompt)
        val message = JSONObject().put("role", "user").put("content", JSONArray().put(text))
        return JSONObject().put("model", FakeAiServer.MODEL).put("messages", JSONArray().put(message)).toString()
    }

    companion object {
        // Gerçek yönergelerin türü ayırt eden parçaları.
        const val ANALYSIS_PROMPT = """{"sorular":[{"tam":true/false}],"komutlar":{}}"""
        const val CHECK_PROMPT = """{"tamam":true/false,"komutlar":{}}"""
        const val TEST_PROMPT = "Görseldeki rengin adını tek sözcükle yaz."

        private const val CHAT_BODY =
            """{"model":"test-model","messages":[{"role":"system","content":"x"},{"role":"user","content":[
            {"type":"text","text":"y"},{"type":"image_url","image_url":{"url":"data:image/jpeg;base64,AA"}},
            {"type":"image_url","image_url":{"url":"data:image/jpeg;base64,BB"}}]}]}"""
    }
}
