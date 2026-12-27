package com.yanlisdefteri.core.ai

import com.yanlisdefteri.core.curriculum.Curriculum
import com.yanlisdefteri.core.model.Difficulty
import com.yanlisdefteri.core.model.PageEdge
import com.yanlisdefteri.core.model.QuestionKind
import com.yanlisdefteri.core.model.RetakeReason
import com.yanlisdefteri.core.model.TagField
import com.yanlisdefteri.core.text.TurkishText
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlin.math.roundToInt

/** Model yanıtının metnini doğrulanmış sonuca çevirir; anlaşılmayan yanıt null olur. */
class AnalysisParser(
    private val curriculum: Curriculum,
) {
    fun analysis(content: String): PhotoAnalysis? =
        ModelJson.find(content, QUESTIONS)?.let { root ->
            val items = root[QUESTIONS].asArray()
            val commands = CommandValidator.commands(root["komutlar"].asObject())
            val turns = commands.quarterTurns ?: 0
            val questions = items.mapNotNull { it.asObject() }.map { question(it, turns) }
            PhotoAnalysis(
                questions = questions,
                commands = commands,
                retake = retake(root) ?: RetakeReason.NoQuestion.takeIf { questions.isEmpty() },
            ).takeIf { root[QUESTIONS] is JsonArray && questions.size == items.size }
        }

    fun check(content: String): CorrectionCheck? {
        val root = ModelJson.find(content, OK)
        return root?.get(OK).asFlag()?.let { ok ->
            val commands = if (ok) EditCommands() else CommandValidator.commands(root?.get("komutlar").asObject())
            CorrectionCheck(ok, commands)
        }
    }

    private fun question(
        source: JsonObject,
        quarterTurns: Int,
    ): AiQuestion {
        val confidence = confidence(source["emin"]).toMutableMap()
        val subject = source["ders"].asText()?.let(curriculum::findSubject)
        val topic = subject?.let { found -> source["konu"].asText()?.let { curriculum.findTopic(found, it) } }
        val kind = source["tip"].asText()?.let { kinds[key(it)] }
        val difficulty = source["zorluk"].asText()?.let { difficulties[key(it)] }
        val number =
            source["no"]
                .asNumber()
                ?.takeIf { it % 1 == 0.0 && it in 1.0..MAX_NUMBER }
                ?.toInt()
                ?.takeIf { AiQuestion.isCertain(TagField.NUMBER, confidence[TagField.NUMBER]) }
        val values =
            mapOf(
                TagField.SUBJECT to subject,
                TagField.TOPIC to topic,
                TagField.KIND to kind,
                TagField.DIFFICULTY to difficulty,
                TagField.NUMBER to number,
            )
        values.filterValues { it == null }.keys.forEach { confidence[it] = 0 }
        return AiQuestion(
            main = source["ana"].asFlag() ?: true,
            number = number,
            box = CommandValidator.box(source["kutu"], quarterTurns),
            complete = source["tam"].asFlag() ?: false,
            missing = source["eksik"].asText(),
            visibleOptions = options(source["gorunen_siklar"]),
            subject = subject,
            topicId = topic?.topic?.id,
            kind = kind,
            difficulty = difficulty,
            confidence = confidence,
        )
    }

    /** Alan bazlı nesne beklenir; tek sayı gelirse bütün alanlara uygulanır. */
    private fun confidence(value: JsonElement?): Map<TagField, Int> {
        val perField = value.asObject()
        return TagField.entries.associateWith { field ->
            val raw = if (perField != null) perField[confidenceKeys.getValue(field)] else value
            raw.asNumber()?.coerceIn(0.0, MAX_CONFIDENCE)?.roundToInt() ?: 0
        }
    }

    private fun options(value: JsonElement?): List<String> =
        value
            .asArray()
            .mapNotNull { it.asText()?.uppercase(TurkishText.locale) }
            .filter { it in OPTION_LETTERS }
            .distinct()

    private fun retake(root: JsonObject): RetakeReason? {
        if (root["tekrar_cek"].asFlag() != true) return null
        return when (root["tekrar_cek_nedeni"].asText()?.let(::key)) {
            "kenar_kesik" -> {
                val edge = root["kesik_kenar"].asText()?.let(::key)
                val found = PageEdge.entries.firstOrNull { key(it.code) == edge || key(it.displayName) == edge }
                RetakeReason.EdgeCut(found)
            }

            "el" -> {
                RetakeReason.HandCovering
            }

            "bulanik" -> {
                RetakeReason.Blurry
            }

            "parlama" -> {
                RetakeReason.Glare
            }

            "cozunurluk" -> {
                RetakeReason.LowResolution
            }

            "soru_yok" -> {
                RetakeReason.NoQuestion
            }

            else -> {
                RetakeReason.Unclear
            }
        }
    }

    private companion object {
        const val QUESTIONS = "sorular"
        const val OK = "tamam"
        const val MAX_NUMBER = 999.0
        const val MAX_CONFIDENCE = 100.0
        val OPTION_LETTERS = setOf("A", "B", "C", "D", "E")

        /** Model Türkçe harfi bazen yazmaz; anahtarlar ASCII'ye indirgenir. */
        fun key(text: String): String =
            TurkishText
                .matchKey(text)
                .replace('ş', 's')
                .replace('ç', 'c')
                .replace('ğ', 'g')
                .replace('ü', 'u')
                .replace('ö', 'o')

        val kinds =
            mapOf(
                "metin" to QuestionKind.TEXT,
                "sekil" to QuestionKind.FIGURE,
                "tablo_grafik" to QuestionKind.TABLE_OR_CHART,
                "tablo veya grafik" to QuestionKind.TABLE_OR_CHART,
                "gunluk_hayat" to QuestionKind.DAILY_LIFE,
                "gunluk hayat" to QuestionKind.DAILY_LIFE,
            )
        val difficulties =
            mapOf(
                "kolay" to Difficulty.EASY,
                "orta" to Difficulty.MEDIUM,
                "zor" to Difficulty.HARD,
            )
        val confidenceKeys =
            mapOf(
                TagField.SUBJECT to "ders",
                TagField.TOPIC to "konu",
                TagField.KIND to "tip",
                TagField.DIFFICULTY to "zorluk",
                TagField.NUMBER to "no",
            )
    }
}
