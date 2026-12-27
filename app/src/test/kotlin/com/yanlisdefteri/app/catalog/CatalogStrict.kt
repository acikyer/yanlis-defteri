package com.yanlisdefteri.app.catalog

/** `-PcatalogStrict` değeri: değersiz verilmesi de sıkı kiptir. */
object CatalogStrict {
    fun parse(value: String?): Boolean =
        when (value) {
            null, "false" -> false
            "", "true" -> true
            else -> throw IllegalArgumentException("catalogStrict 'true' ya da 'false' olmalı: '$value'")
        }
}
