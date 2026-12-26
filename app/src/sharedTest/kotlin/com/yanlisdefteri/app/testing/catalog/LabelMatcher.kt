package com.yanlisdefteri.app.testing.catalog

/** `{n} fotoğrafı işle` gibi bir liste etiketini eşleştirir; `{...}` en az bir karakterdir. */
class LabelTemplate(
    val template: String,
    private val values: Map<String, Set<String>> = emptyMap(),
) {
    private val placeholders = placeholderPattern.findAll(template).map { it.groupValues[1] }.toList()
    private val literal = placeholderPattern.replace(template, "")

    /** Hiç harf ya da rakam içermeyen etiket her yazıya uyar. */
    val isPure: Boolean = placeholders.isNotEmpty() && literal.none { it.isLetterOrDigit() }
    val literalLength: Int = literal.length
    val placeholderCount: Int = placeholders.size

    /** İzin verilen değeri verilmemiş yer tutucular; `{n}` kendiliğinden sayıdır. */
    val unboundPlaceholders: List<String> = placeholders.filter { it != NUMBER && it !in values }

    private val regex = Regex(buildPattern(), RegexOption.DOT_MATCHES_ALL)

    fun matches(label: String): Boolean = regex.matches(label)

    private fun buildPattern(): String {
        val pattern = StringBuilder()
        var end = 0
        placeholderPattern.findAll(template).forEach { match ->
            pattern.append(Regex.escape(template.substring(end, match.range.first)))
            pattern.append(groupFor(match.groupValues[1]))
            end = match.range.last + 1
        }
        return pattern.append(Regex.escape(template.substring(end))).toString()
    }

    private fun groupFor(name: String): String {
        val allowed = values[name]
        return when {
            allowed != null -> allowed.sortedByDescending { it.length }.joinToString("|", "(?:", ")") { Regex.escape(it) }
            name == NUMBER -> "\\d+"
            else -> ".+"
        }
    }

    private companion object {
        const val NUMBER = "n"
        val placeholderPattern = Regex("\\{([^{}]+)\\}")
    }
}

/** Birden çok satır uyarsa en uzun sabit yazısı, eşitse en az yer tutucusu olan seçilir. */
class LabelMatcher(
    val rows: List<CatalogRow>,
    values: Map<String, Set<String>> = emptyMap(),
) {
    private val templates = rows.map { it to LabelTemplate(it.label, values) }

    init {
        val open = templates.filter { (_, template) -> template.isPure && template.unboundPlaceholders.isNotEmpty() }
        require(open.isEmpty()) {
            "Bu etiketler her yazıya uyar, izin verilen değerler verilmeli: " +
                open.joinToString { (row, template) -> "${row.code} ${row.label} -> ${template.unboundPlaceholders}" }
        }
    }

    fun match(label: String): CatalogRow? = bestOf(listOf(label))

    /** Bir öğenin birden çok okunabilir adı olabilir; hepsinin içinden en belirgin satır döner. */
    fun bestOf(labels: List<String>): CatalogRow? =
        templates
            .filter { (_, template) -> labels.any(template::matches) }
            .sortedWith(compareBy({ -it.second.literalLength }, { it.second.placeholderCount }))
            .firstOrNull()
            ?.first

    /** Aynı etiketli satırlar tek düğmeyle görülmüş sayılır. */
    fun unseen(seen: Collection<CatalogRow>): List<CatalogRow> {
        val labels = seen.mapTo(mutableSetOf()) { it.label }
        return rows.filter { it.label !in labels }
    }
}
