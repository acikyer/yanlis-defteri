package com.yanlisdefteri.core.text

object TestName {
    private val numbered = Regex("(?:test ?)?([0-9]+)")

    /** Kaydedilecek test adı; boşsa null. [existing] aynı kitaptaki adlardır. */
    fun canonical(
        raw: String,
        existing: Collection<String> = emptyList(),
    ): String? {
        val collapsed = raw.split(Regex("[\\s\\p{Z}]+")).filter { it.isNotEmpty() }.joinToString(" ")
        if (collapsed.isEmpty()) return null
        val number = numbered.matchEntire(TurkishText.matchKey(collapsed))?.groupValues?.get(1)
        val name = number?.let { "Test $it" } ?: collapsed
        val key = TurkishText.matchKey(name)
        return existing.firstOrNull { TurkishText.matchKey(it) == key } ?: name
    }
}
