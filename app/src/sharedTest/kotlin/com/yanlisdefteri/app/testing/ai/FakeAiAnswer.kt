package com.yanlisdefteri.app.testing.ai

import org.json.JSONArray
import org.json.JSONObject

/** Yapay zekânın iç yanıtının alan adları yalnız buradadır; protokol değişirse tek yer güncellenir. */
object FakeAiAnswer {
    data class Question(
        val number: Int = 7,
        val box: List<Int> = listOf(80, 100, 920, 620),
        val complete: Boolean = true,
        val missing: String? = null,
        val options: List<String> = listOf("A", "B", "C", "D"),
        val subject: String = "Matematik",
        val topic: String = "Üçgenler",
        val confidence: Int = 92,
    )

    data class Commands(
        val rotate: Int = 0,
        val shadow: String = "orta",
        val shadowPlace: String = "",
        val contrast: String = "yok",
        val sharpness: String = "hafif",
    )

    fun build(
        questions: List<Question> = listOf(Question()),
        commands: Commands = Commands(),
        retakeReason: String? = null,
    ): String =
        JSONObject()
            .put("sorular", JSONArray(questions.map(::question)))
            .put("komutlar", commands(commands))
            .put("tekrar_cek", retakeReason != null)
            .put("tekrar_cek_nedeni", retakeReason ?: JSONObject.NULL)
            .toString()

    /** Listede olmayan konu ve sınır dışı komutlar. */
    fun outOfRange(): String =
        build(
            questions = listOf(Question(topic = "Listede Olmayan Konu", box = listOf(-200, 0, 1400, 2000))),
            commands = Commands(rotate = 137, shadow = "asiri", contrast = "cok", sharpness = "999"),
        )

    private fun question(question: Question): JSONObject =
        JSONObject()
            .put("no", question.number)
            .put("kutu", JSONArray(question.box))
            .put("tam", question.complete)
            .put("eksik", question.missing ?: JSONObject.NULL)
            .put("gorunen_siklar", JSONArray(question.options))
            .put("ders", question.subject)
            .put("konu", question.topic)
            .put("emin", question.confidence)

    private fun commands(commands: Commands): JSONObject =
        JSONObject()
            .put("dondur", commands.rotate)
            .put("golge", commands.shadow)
            .put("golge_yeri", commands.shadowPlace)
            .put("kontrast", commands.contrast)
            .put("netlik", commands.sharpness)
}
