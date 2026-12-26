package com.yanlisdefteri.app.testing.ai

import org.json.JSONArray
import org.json.JSONObject

/** Yapay zekânın iç yanıtının alan adları yalnız buradadır; protokol değişirse tek yer güncellenir. */
object FakeAiAnswer {
    data class Confidence(
        val subject: Int = 92,
        val topic: Int = 92,
        val kind: Int = 92,
        val difficulty: Int = 92,
        val number: Int = 92,
    )

    data class Question(
        val main: Boolean = true,
        val number: Int? = 7,
        val box: List<Int> = listOf(80, 100, 920, 620),
        val complete: Boolean = true,
        val missing: String? = null,
        val options: List<String> = listOf("A", "B", "C", "D"),
        val subject: String = "Matematik",
        val topic: String = "Üçgenler",
        val kind: String = "sekil",
        val difficulty: String = "orta",
        val confidence: Confidence = Confidence(),
    )

    data class Commands(
        val rotate: Int = 0,
        val shadow: String = "orta",
        val shadowPlace: String = "",
        val contrast: String = "yok",
        val sharpness: String = "hafif",
        val corners: List<List<Int>>? = null,
    )

    /** İlk analiz yanıtı. */
    fun build(
        questions: List<Question> = listOf(Question()),
        commands: Commands = Commands(),
        retakeReason: String? = null,
        cutEdge: String? = null,
    ): String =
        JSONObject()
            .put("sorular", JSONArray(questions.map(::question)))
            .put("komutlar", commands(commands).put("koseler", corners(commands.corners)))
            .put("tekrar_cek", retakeReason != null)
            .put("tekrar_cek_nedeni", retakeReason ?: JSONObject.NULL)
            .put("kesik_kenar", cutEdge ?: JSONObject.NULL)
            .toString()

    /** Düzeltilmiş görsele bakılan kontrol turunun yanıtı; köşe istenmez. */
    fun buildCheck(
        ok: Boolean = true,
        commands: Commands = Commands(),
    ): String =
        JSONObject()
            .put("tamam", ok)
            .put("komutlar", commands(commands))
            .toString()

    /** Listede olmayan konu ve ayrıştırıcının sınırlarını aşan değerler. */
    fun outOfRange(): String =
        build(
            questions =
                listOf(
                    Question(
                        number = 1500,
                        box = listOf(-200, 0, 1400, 2000),
                        options = listOf("Z"),
                        topic = "Listede Olmayan Konu",
                        kind = "bilinmeyen",
                        difficulty = "bilinmeyen",
                        confidence = Confidence(subject = 250, topic = 250, kind = 250, difficulty = -5, number = 250),
                    ),
                ),
            commands = wildCommands.copy(corners = wildCorners),
        )

    fun outOfRangeCheck(): String = buildCheck(ok = false, commands = wildCommands)

    private val wildCorners = listOf(listOf(0, 0), listOf(1000, 0), listOf(1000, 1000), listOf(0, 9000))

    private val wildCommands = Commands(rotate = 500, shadow = "250", contrast = "asiri", sharpness = "999")

    private fun question(question: Question): JSONObject =
        JSONObject()
            .put("ana", question.main)
            .put("no", question.number ?: JSONObject.NULL)
            .put("kutu", JSONArray(question.box))
            .put("tam", question.complete)
            .put("eksik", question.missing ?: JSONObject.NULL)
            .put("gorunen_siklar", JSONArray(question.options))
            .put("ders", question.subject)
            .put("konu", question.topic)
            .put("tip", question.kind)
            .put("zorluk", question.difficulty)
            .put("emin", confidence(question.confidence))

    private fun confidence(confidence: Confidence): JSONObject =
        JSONObject()
            .put("ders", confidence.subject)
            .put("konu", confidence.topic)
            .put("tip", confidence.kind)
            .put("zorluk", confidence.difficulty)
            .put("no", confidence.number)

    private fun commands(commands: Commands): JSONObject =
        JSONObject()
            .put("dondur", commands.rotate)
            .put("golge", commands.shadow)
            .put("golge_yeri", commands.shadowPlace)
            .put("kontrast", commands.contrast)
            .put("netlik", commands.sharpness)

    private fun corners(corners: List<List<Int>>?): Any =
        corners?.let { points -> JSONArray(points.map(::JSONArray)) } ?: JSONObject.NULL
}
