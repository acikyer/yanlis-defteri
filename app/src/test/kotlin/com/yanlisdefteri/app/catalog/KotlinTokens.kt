package com.yanlisdefteri.app.catalog

internal enum class TokenKind { WORD, STRING, SYMBOL }

/** [glued], öncesinde boşluk olmadığını söyler; `return@etiket` ek açıklamadan böyle ayrılır. */
internal data class Token(
    val kind: TokenKind,
    val text: String,
    val glued: Boolean = false,
)

/** Kotlin kaynağını yorumları atarak parçalar; metin içindeki yorum ve ayraç işaretleri kodu etkilemez. */
internal class KotlinTokens(
    private val source: String,
) {
    private val tokens = mutableListOf<Token>()
    private var position = 0
    private var spaced = true

    fun read(): List<Token> {
        while (position < source.length) next()
        return tokens
    }

    private fun next() {
        val current = source[position]
        when {
            current.isWhitespace() -> skipTo(position + 1)
            source.startsWith("//", position) -> skipTo(endOfLine())
            source.startsWith("/*", position) -> skipBlockComment()
            current == '"' -> readString()
            current == '\'' -> readCharacter()
            current == '`' -> readBacktick()
            current.isLetterOrDigit() || current == '_' -> readWord()
            else -> add(TokenKind.SYMBOL, current.toString(), position + 1)
        }
    }

    private fun skipTo(end: Int) {
        position = end
        spaced = true
    }

    private fun add(
        kind: TokenKind,
        text: String,
        end: Int,
    ) {
        tokens += Token(kind, text, !spaced)
        position = end
        spaced = false
    }

    private fun endOfLine(): Int = source.indexOf('\n', position).takeIf { it >= 0 } ?: source.length

    private fun skipBlockComment() {
        var depth = 0
        do {
            when {
                source.startsWith("/*", position) -> {
                    depth++
                    position += 2
                }

                source.startsWith("*/", position) -> {
                    depth--
                    position += 2
                }

                else -> {
                    position++
                }
            }
        } while (depth > 0 && position < source.length)
        spaced = true
    }

    private fun readWord() {
        var end = position
        while (end < source.length && (source[end].isLetterOrDigit() || source[end] == '_')) end++
        add(TokenKind.WORD, source.substring(position, end), end)
    }

    private fun readBacktick() {
        val end = source.indexOf('`', position + 1)
        require(end > 0) { "Kapanmayan ters tırnak" }
        add(TokenKind.WORD, source.substring(position + 1, end), end + 1)
    }

    private fun readCharacter() {
        var end = position + 1
        while (end < source.length && source[end] != '\'') end += if (source[end] == '\\') 2 else 1
        add(TokenKind.STRING, "", end + 1)
    }

    private fun readString() {
        val raw = source.startsWith("\"\"\"", position)
        val quote = if (raw) "\"\"\"" else "\""
        val start = position + quote.length
        var end = start
        while (end < source.length && !source.startsWith(quote, end)) {
            end =
                when {
                    source.startsWith("\${", end) -> endOfTemplate(end + 2)
                    !raw && source[end] == '\\' -> end + 2
                    else -> end + 1
                }
        }
        // Ham metnin sonundaki fazla tırnaklar metne aittir.
        while (raw && source.startsWith("\"\"\"\"", end)) end++
        require(end < source.length) { "Kapanmayan metin" }
        add(TokenKind.STRING, source.substring(start, end), end + quote.length)
    }

    private fun endOfTemplate(start: Int): Int {
        val inner = KotlinTokens(source)
        inner.position = start
        var depth = 1
        while (depth > 0 && inner.position < source.length) {
            val count = inner.tokens.size
            inner.next()
            if (inner.tokens.size > count && inner.tokens.last().kind == TokenKind.SYMBOL) {
                depth += braceChange(inner.tokens.last().text)
            }
        }
        return inner.position
    }

    private fun braceChange(symbol: String): Int =
        when (symbol) {
            "{" -> 1
            "}" -> -1
            else -> 0
        }
}
