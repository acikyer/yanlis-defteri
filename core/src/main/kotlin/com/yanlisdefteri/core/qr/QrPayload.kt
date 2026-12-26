package com.yanlisdefteri.core.qr

sealed interface QrScan {
    data class Question(
        val questionId: String,
    ) : QrScan

    /** Uygulamanın daha yeni bir sürümünün ürettiği karekod. */
    data object NewerVersion : QrScan

    data object Foreign : QrScan
}

object QrPayload {
    private const val PREFIX = "yanlisdefteri:q"
    private const val VERSION = 1
    private val id = Regex("[A-Za-z0-9_-]{1,64}")
    private val payload = Regex("${Regex.escape(PREFIX)}([0-9]{1,4}):(.*)")

    fun encode(questionId: String): String {
        require(id.matches(questionId)) { "Soru kimliği karekoda yazılamaz." }
        return "$PREFIX$VERSION:$questionId"
    }

    fun decode(text: String): QrScan {
        val match = payload.matchEntire(text) ?: return QrScan.Foreign
        val (version, questionId) = match.destructured
        return when {
            version.toInt() > VERSION -> QrScan.NewerVersion
            version.toInt() < VERSION || !id.matches(questionId) -> QrScan.Foreign
            else -> QrScan.Question(questionId)
        }
    }
}
