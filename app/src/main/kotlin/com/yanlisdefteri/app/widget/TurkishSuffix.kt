package com.yanlisdefteri.app.widget

private val unitSuffixes = listOf("ı", "i", "si", "ü", "ü", "i", "sı", "si", "i", "u")
private val tenSuffixes = listOf("", "u", "si", "u", "ı", "si", "ı", "i", "i", "ı")

private const val TEN = 10
private const val HUNDRED = 100
private const val THOUSAND = 1_000
private const val MILLION = 1_000_000
private const val BILLION = 1_000_000_000

/** Sayıya üçüncü tekil iyelik eki: 4’ü, 6’sı, 10’u. Ek, okunuştaki son sözcüğe uyar. */
fun withPossessiveSuffix(number: Int): String {
    require(number >= 0) { "Sayı eksi olamaz: $number" }
    val suffix =
        when {
            number == 0 -> unitSuffixes[0]
            number % TEN != 0 -> unitSuffixes[number % TEN]
            number % HUNDRED != 0 -> tenSuffixes[number % HUNDRED / TEN]
            number % THOUSAND != 0 -> "ü"
            number % MILLION != 0 -> "i"
            number % BILLION != 0 -> "u"
            else -> "ı"
        }
    return "$number’$suffix"
}
