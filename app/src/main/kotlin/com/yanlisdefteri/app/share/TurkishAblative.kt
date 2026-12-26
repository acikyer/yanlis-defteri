package com.yanlisdefteri.app.share

import java.util.Locale

private const val BACK_VOWELS = "aıou"
private const val VOWELS = "aeıioöuü"
private const val VOICELESS = "çfhkpsşt"
private const val TURKISH_ONLY = "çğışöü"

// Yabancı adlarda ek yazılışa değil okunuşa göre gelir ("Drive" -> "drayv’dan").
private val KNOWN_SUFFIXES =
    mapOf(
        "whatsapp" to "’tan",
        "business" to "’ten",
        "galeri" to "’den",
        "drive" to "’dan",
        "gmail" to "’den",
        "telegram" to "’dan",
        "instagram" to "’dan",
        "chrome" to "’dan",
        "discord" to "’dan",
    )

/** Uygulama adına gelecek ayrılma eki; okunuşundan emin olunamayan adlarda null. */
fun ablativeSuffix(name: String): String? {
    val word = name.trim().substringAfterLast(' ')
    return KNOWN_SUFFIXES[word.lowercase(Locale.ROOT)] ?: turkishSuffix(word.lowercase(Locale.forLanguageTag("tr-TR")))
}

private fun turkishSuffix(word: String): String? {
    val looksTurkish = word.any { it in TURKISH_ONLY } || word.endsWith("lar") || word.endsWith("ler")
    val vowel = word.lastOrNull { it in VOWELS }
    if (!looksTurkish || vowel == null || !word.last().isLetter()) return null
    val consonant = if (word.last() in VOICELESS) 't' else 'd'
    val harmony = if (vowel in BACK_VOWELS) 'a' else 'e'
    return "’$consonant${harmony}n"
}
