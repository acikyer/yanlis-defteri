package com.yanlisdefteri.core.ai

import com.yanlisdefteri.core.text.TurkishText
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

// Model yanıtlarında tür hatası olağan; okuyucular yanlış türde null döner.

internal fun JsonElement?.asObject(): JsonObject? = this as? JsonObject

internal fun JsonElement?.asArray(): List<JsonElement> = (this as? JsonArray).orEmpty()

internal fun JsonElement?.asText(): String? {
    val primitive = (this as? JsonPrimitive)?.takeUnless { it is JsonNull }
    return primitive?.content?.trim()?.takeIf { it.isNotEmpty() && it != "null" }
}

internal fun JsonElement?.asNumber(): Double? = asText()?.toDoubleOrNull()?.takeIf { it.isFinite() }

internal fun JsonElement?.asFlag(): Boolean? =
    when (asText()?.let(TurkishText::matchKey)) {
        "true", "evet" -> true
        "false", "hayir" -> false
        else -> null
    }

internal object ModelJson {
    private const val MAX_ATTEMPTS = 20

    /** Kod çiti ve çevredeki fazla metin atlanır; [requiredKey] taşıyan ilk nesne döner. */
    fun find(
        content: String,
        requiredKey: String,
    ): JsonObject? {
        var start = content.indexOf('{')
        var attempts = 0
        while (start >= 0 && attempts < MAX_ATTEMPTS) {
            val parsed = closingBrace(content, start)?.let { parse(content.substring(start, it + 1)) }
            if (parsed != null && requiredKey in parsed) return parsed
            start = content.indexOf('{', start + 1)
            attempts++
        }
        return null
    }

    fun parse(text: String): JsonObject? =
        try {
            Json.parseToJsonElement(text) as? JsonObject
        } catch (ignored: SerializationException) {
            null
        }

    private fun closingBrace(
        text: String,
        start: Int,
    ): Int? {
        var depth = 0
        var quoted = false
        var index = start
        while (index < text.length) {
            val char = text[index]
            when {
                quoted && char == '\\' -> index++
                char == '"' -> quoted = !quoted
                !quoted && char == '{' -> depth++
                !quoted && char == '}' -> if (--depth == 0) return index
            }
            index++
        }
        return null
    }
}
