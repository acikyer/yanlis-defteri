package com.yanlisdefteri.app.testing.catalog

/** docs/test tablosundaki bir satır; akış listesinde [label] akışın adıdır. */
data class CatalogRow(
    val section: String,
    val code: String,
    val label: String,
    val expected: String,
)

object CatalogParser {
    private const val COLUMNS = 3
    private val codePattern = Regex("[A-Z]+-\\d+")
    private val separatorPattern = Regex("\\|(\\s*:?-+:?\\s*\\|)+")
    private val headingPattern = Regex("#+\\s+(.+)")

    /** Bozuk satırı atlamaz; dosyadaki bütün sorunlar tek hatada bildirilir. */
    fun parse(markdown: String): List<CatalogRow> {
        val state = State()
        markdown.lines().forEachIndexed { index, raw -> state.read(index + 1, raw.trim()) }
        state.endTable()
        state.checkDuplicates()
        require(state.errors.isEmpty()) { "Liste okunamadı:\n" + state.errors.joinToString("\n") }
        return state.rows
    }

    private class State {
        val rows = mutableListOf<CatalogRow>()
        val errors = mutableListOf<String>()
        private var section: String? = null
        private var tableLine = 0
        private var headerLine = 0

        fun read(
            number: Int,
            line: String,
        ) {
            if (line.startsWith("|")) {
                readTableLine(number, line)
                return
            }
            endTable()
            val heading = headingPattern.matchEntire(line)
            if (heading != null) section = heading.groupValues[1].trim()
            if (line.contains('|') && codePattern.containsMatchIn(line.substringBefore('|'))) {
                errors += "Satır $number: tablo satırı '|' ile başlamıyor"
            }
        }

        fun endTable() {
            if (tableLine == 1) errors += "Satır $headerLine: tabloda ayraç satırı yok"
            tableLine = 0
        }

        private fun readTableLine(
            number: Int,
            line: String,
        ) {
            tableLine++
            when (tableLine) {
                1 -> readHeader(number, line)
                2 -> if (!separatorPattern.matches(line)) errors += "Satır $number: ayraç satırı bekleniyordu"
                else -> readRow(number, line)
            }
        }

        private fun readHeader(
            number: Int,
            line: String,
        ) {
            headerLine = number
            if (cells(line).firstOrNull() != "Kod") errors += "Satır $number: tablo başlığı 'Kod' ile başlamalı"
        }

        private fun readRow(
            number: Int,
            line: String,
        ) {
            val cells = cells(line)
            val name = section
            when {
                !line.endsWith("|") || cells.size != COLUMNS ->
                    errors += "Satır $number: $COLUMNS hücre olmalı ve satır '|' ile bitmeli"
                cells.any { it.isEmpty() } -> errors += "Satır $number: boş hücre"
                !codePattern.matches(cells[0]) -> errors += "Satır $number: geçersiz kod '${cells[0]}'"
                name == null -> errors += "Satır $number: tablonun üstünde başlık yok"
                else -> rows += CatalogRow(name, cells[0], cells[1], cells[2])
            }
        }

        fun checkDuplicates() {
            rows.groupBy { it.code }.filterValues { it.size > 1 }.keys.forEach { errors += "Kod birden çok kez geçiyor: $it" }
        }

        private fun cells(line: String): List<String> =
            line
                .removePrefix("|")
                .removeSuffix("|")
                .split('|')
                .map { it.trim() }
    }
}
