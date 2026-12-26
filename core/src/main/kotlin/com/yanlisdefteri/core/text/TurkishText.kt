package com.yanlisdefteri.core.text

import java.text.Collator
import java.util.Locale

object TurkishText {
    val locale: Locale = Locale.forLanguageTag("tr-TR")

    private const val APOSTROPHES = "'’‘`´ʼ′"

    /** Karakter sayısını korur; eşleşen aralık özgün metinde de aynı yeri gösterir. */
    fun fold(text: String): String = buildString(text.length) { text.forEach { append(foldChar(it)) } }

    private fun foldChar(char: Char): Char =
        when {
            // yazım karışık olduğu için ı, i, I ve İ eşlemede tek harftir
            char == 'İ' || char == 'I' || char == 'ı' -> 'i'

            char == 'Â' || char == 'â' -> 'a'

            char == 'Î' || char == 'î' -> 'i'

            char == 'Û' || char == 'û' -> 'u'

            char in APOSTROPHES -> '\''

            char.isWhitespace() -> ' '

            else -> char.lowercaseChar()
        }

    /** Ad eşlemede büyük/küçük harf, kesme işareti türü ve boşluk farkını yok sayar. */
    fun matchKey(text: String): String = fold(text).split(' ').filter { it.isNotEmpty() }.joinToString(" ")

    fun comparator(): Comparator<String> {
        val collator = Collator.getInstance(locale)
        return Comparator { a, b -> collator.compare(a, b) }
    }
}
