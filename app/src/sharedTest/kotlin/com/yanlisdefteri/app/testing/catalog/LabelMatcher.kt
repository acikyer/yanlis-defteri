package com.yanlisdefteri.app.testing.catalog

/** `{n} fotoğrafı işle` gibi bir liste etiketini eşleştirir; `{...}` en az bir karakterdir. */
class LabelTemplate(
    val template: String,
    private val values: Map<String, Set<String>> = emptyMap(),
) {
    private val placeholders = placeholderPattern.findAll(template).map { it.groupValues[1] }.toList()
    val literalLength: Int = placeholderPattern.replace(template, "").length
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
        val open = templates.filter { (_, template) -> template.unboundPlaceholders.isNotEmpty() }
        require(open.isEmpty()) {
            "Bu etiketlerdeki yer tutucuların izin verilen değerleri verilmeli: " +
                open.joinToString { (row, template) -> "${row.code} ${row.label} -> ${template.unboundPlaceholders}" }
        }
    }

    fun match(label: String): CatalogRow? = bestOf(listOf(label))

    /** [labels] önce bütün adı, sonra yazı parçalarını taşır; parça eşleşmesi yalnız [fragmentCodes] satırlarına açıktır. */
    fun bestOf(
        labels: List<String>,
        fragmentCodes: Set<String> = emptySet(),
    ): CatalogRow? =
        templates
            .filter { (row, template) ->
                val readable = if (row.code in fragmentCodes) labels else labels.take(1)
                readable.any(template::matches)
            }.sortedWith(compareBy({ -it.second.literalLength }, { it.second.placeholderCount }))
            .firstOrNull()
            ?.first

    /** Aynı etiketli satırlar tek düğmeyle görülmüş sayılır. */
    fun unseen(seen: Collection<CatalogRow>): List<CatalogRow> {
        val labels = seen.mapTo(mutableSetOf()) { it.label }
        return rows.filter { it.label !in labels }
    }
}
