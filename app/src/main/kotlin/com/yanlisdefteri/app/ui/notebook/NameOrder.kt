package com.yanlisdefteri.app.ui.notebook

import com.yanlisdefteri.core.text.TurkishText
import java.math.BigInteger

private val NAME_PARTS = Regex("\\d+|\\D+")

/** Türkçe harf sırası; rakam dizileri sayı olarak karşılaştırılır. */
internal fun turkishNameOrder(): Comparator<String> {
    val collator = TurkishText.comparator()
    return Comparator { left, right ->
        val first = NAME_PARTS.findAll(left).map { it.value }.toList()
        val second = NAME_PARTS.findAll(right).map { it.value }.toList()
        first
            .zip(second) { a, b -> compareParts(a, b, collator) }
            .firstOrNull { it != 0 } ?: first.size.compareTo(second.size)
    }
}

private fun compareParts(
    a: String,
    b: String,
    collator: Comparator<String>,
): Int =
    if (a.first().isDigit() && b.first().isDigit()) {
        BigInteger(a).compareTo(BigInteger(b))
    } else {
        collator.compare(a, b)
    }
