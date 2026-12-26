package com.yanlisdefteri.app.scan

private const val PREFIX = "YD1:"

/** Karekodun içeriği: sürüm öneki ve soru kimliği. */
object QuestionCode {
    fun encode(questionId: Long): String = "$PREFIX$questionId"

    /** Uygulamaya ait olmayan kod için null döner. */
    fun decode(content: String): Long? =
        content
            .takeIf { it.startsWith(PREFIX) }
            ?.removePrefix(PREFIX)
            ?.takeIf { id -> id.all { it in '0'..'9' } }
            ?.toLongOrNull()
            ?.takeIf { it > 0 }
}
