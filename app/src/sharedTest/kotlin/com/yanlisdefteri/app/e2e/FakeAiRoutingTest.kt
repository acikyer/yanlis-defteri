package com.yanlisdefteri.app.e2e

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.yanlisdefteri.app.testing.ai.AiReply
import com.yanlisdefteri.app.testing.ai.AiRequestKind
import com.yanlisdefteri.app.testing.ai.FakeAiClient
import com.yanlisdefteri.app.testing.ai.FakeAiServer
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class FakeAiRoutingTest {
    private val server = FakeAiServer()
    private val client = FakeAiClient(server)

    @After
    fun close() = server.close()

    @Test
    fun checkRoundsDoNotConsumeScriptedAnalysisReplies() {
        server.enqueue(AiReply(answer = "ilk"), AiReply(answer = "ikinci"))

        assertEquals("ilk", client.answer(FakeAiClient.ANALYSIS_PROMPT))
        assertEquals(true, JSONObject(client.answer(FakeAiClient.CHECK_PROMPT)).getBoolean("tamam"))
        assertEquals("ikinci", client.answer(FakeAiClient.ANALYSIS_PROMPT))
        val kinds = listOf(AiRequestKind.ANALYSIS, AiRequestKind.CHECK, AiRequestKind.ANALYSIS)
        assertEquals(kinds, server.requests.map { it.kind })
    }

    @Test
    fun checkRoundsFollowTheirOwnScript() {
        server.enqueueCheck(AiReply(answer = "kontrol"))

        assertEquals(true, JSONObject(client.answer(FakeAiClient.ANALYSIS_PROMPT)).has("sorular"))
        assertEquals("kontrol", client.answer(FakeAiClient.CHECK_PROMPT))
    }

    @Test
    fun connectionTestIsAnsweredWithTheColour() {
        assertEquals("Kırmızı", client.answer(FakeAiClient.TEST_PROMPT))
        assertEquals(AiRequestKind.CONNECTION_TEST, server.requests.single().kind)
    }
}
