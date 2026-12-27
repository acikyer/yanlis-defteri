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
import org.junit.Assert.assertFalse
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
    fun outOfRangeAnswerExceedsTheLimitsAndUsesAnUnlistedTopic() {
        server.enqueue(AiReply(AiMode.OUT_OF_RANGE))

        val answer = JSONObject(client.answer())

        val question = answer.getJSONArray("sorular").getJSONObject(0)
        assertEquals("Listede Olmayan Konu", question.getString("konu"))
        assertTrue(question.getInt("no") > 999)
        assertTrue(question.getJSONArray("kutu").getInt(2) > 1050)
        assertTrue(question.getJSONObject("emin").getInt("konu") > 100)
        val commands = answer.getJSONObject("komutlar")
        assertTrue(commands.getInt("dondur") > 180)
        assertTrue(commands.getInt("golge") > 100)
        assertTrue(commands.getJSONArray("koseler").getJSONArray(3).getInt(1) > 1050)
    }

    @Test
    fun outOfRangeCheckRoundKeepsTheCheckShape() {
        server.checkFallback = AiReply(AiMode.OUT_OF_RANGE)

        val answer = JSONObject(client.answer(FakeAiClient.CHECK_PROMPT))

        assertFalse(answer.getBoolean("tamam"))
        assertTrue(answer.getJSONObject("komutlar").getInt("dondur") > 180)
    }

    @Test
    fun analysisAnswerCarriesEveryProtocolField() {
        val answer = JSONObject(FakeAiAnswer.build())

        assertEquals(setOf("sorular", "komutlar", "tekrar_cek", "tekrar_cek_nedeni", "kesik_kenar"), keys(answer))
        val question = answer.getJSONArray("sorular").getJSONObject(0)
        val questionFields = "ana no kutu tam eksik gorunen_siklar ders konu tip zorluk emin"
        assertEquals(questionFields.split(" ").toSet(), keys(question))
        assertEquals("ders konu tip zorluk no".split(" ").toSet(), keys(question.getJSONObject("emin")))
        val commandFields = "dondur golge golge_yeri kontrast netlik koseler"
        assertEquals(commandFields.split(" ").toSet(), keys(answer.getJSONObject("komutlar")))
    }

    @Test
    fun checkAnswerCarriesOnlyTheVerdictAndCommands() {
        val answer = JSONObject(FakeAiAnswer.buildCheck(ok = false, commands = FakeAiAnswer.Commands(rotate = 3)))

        assertEquals(setOf("tamam", "komutlar"), keys(answer))
        assertFalse(answer.getBoolean("tamam"))
        assertEquals(3, answer.getJSONObject("komutlar").getInt("dondur"))
        assertFalse(answer.getJSONObject("komutlar").has("koseler"))
    }

    @Test
    fun retakeReasonAndCutEdgeAreCarried() {
        server.fallback = AiReply(answer = FakeAiAnswer.build(retakeReason = "kenar_kesik", cutEdge = "ust"))

        val answer = JSONObject(client.answer())

        assertTrue(answer.getBoolean("tekrar_cek"))
        assertEquals("kenar_kesik", answer.getString("tekrar_cek_nedeni"))
        assertEquals("ust", answer.getString("kesik_kenar"))
    }

    private fun keys(json: JSONObject) = json.keys().asSequence().toSet()
}
