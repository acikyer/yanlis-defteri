package com.yanlisdefteri.app.e2e

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.yanlisdefteri.app.testing.ai.AiMode
import com.yanlisdefteri.app.testing.ai.AiReply
import com.yanlisdefteri.app.testing.ai.FakeAiAnswer
import com.yanlisdefteri.app.testing.ai.FakeAiClient
import com.yanlisdefteri.app.testing.ai.FakeAiServer
import org.json.JSONException
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class FakeAiAnswerTest {
    private val server = FakeAiServer()
    private val client = FakeAiClient(server)

    @After
    fun close() = server.close()

    @Test
    fun fencedAnswerWrapsValidJsonInText() {
        server.enqueue(AiReply(AiMode.FENCED))

        val content = client.answer()

        assertTrue(content.startsWith("İşte sonuç"))
        val inner = content.substringAfter("```json\n").substringBefore("\n```")
        assertEquals(false, JSONObject(inner).getBoolean("tekrar_cek"))
    }

    @Test
    fun malformedAnswerCannotBeParsed() {
        server.enqueue(AiReply(AiMode.MALFORMED))

        val content = client.answer()

        assertThrows(JSONException::class.java) { JSONObject(content) }
    }

    @Test
    fun outOfRangeAnswerCarriesUnknownTopicAndWildCommands() {
        server.enqueue(AiReply(AiMode.OUT_OF_RANGE))

        val answer = JSONObject(client.answer())

        assertEquals("Listede Olmayan Konu", answer.getJSONArray("sorular").getJSONObject(0).getString("konu"))
        assertEquals(137, answer.getJSONObject("komutlar").getInt("dondur"))
    }

    @Test
    fun retakeReasonIsCarried() {
        server.fallback = AiReply(answer = FakeAiAnswer.build(retakeReason = "bulanık"))

        assertEquals("bulanık", JSONObject(client.answer()).getString("tekrar_cek_nedeni"))
    }
}
