package com.yanlisdefteri.app.catalog

/** Sınıf ve işlev bildirimlerini ek açıklamalarıyla izler. */
internal class TestDeclarations(
    private val tokens: List<Token>,
    private val file: String,
) {
    private class Marks {
        var test = false
        var ignored = false
        val codes = mutableListOf<String>()
    }

    private class Scope(
        val marks: Marks?,
        val ignored: Boolean,
    ) {
        var hasTests = false
    }

    private val covered = mutableListOf<String>()
    private val scopes = ArrayDeque<Scope>()
    private var pending = Marks()
    private var awaitingBody: Marks? = null
    private var parentheses = 0
    private var index = 0

    fun coveredCodes(): List<String> {
        while (index < tokens.size) {
            val token = tokens[index++]
            when (token.kind) {
                TokenKind.SYMBOL -> symbol(token)
                TokenKind.WORD -> word(token.text)
                TokenKind.STRING -> Unit
            }
        }
        return covered
    }

    private fun symbol(token: Token) {
        when (token.text) {
            "@" -> annotation(token)
            "(" -> parentheses++
            ")" -> parentheses--
            "{" -> open()
            "}" -> close()
        }
    }

    private fun word(text: String) {
        val qualified = tokens.getOrNull(index - 2)?.text == ":"
        when {
            text == "fun" -> {
                function()
            }

            (text == "class" && !qualified) || text == "object" || text == "interface" -> {
                awaitingBody = pending
                pending = Marks()
            }

            (text == "val" || text == "var") && parentheses == 0 -> {
                pending = Marks()
            }
        }
    }

    private fun function() {
        awaitingBody = null
        val marks = pending
        pending = Marks()
        val ignored = marks.ignored || scopes.lastOrNull()?.ignored == true
        if (!marks.test || ignored) return
        covered += marks.codes
        scopes.lastOrNull()?.hasTests = true
    }

    private fun open() {
        val marks = awaitingBody.takeIf { parentheses == 0 }
        if (marks != null) awaitingBody = null
        val ignored = marks?.ignored == true || scopes.lastOrNull()?.ignored == true
        scopes.addLast(Scope(marks, ignored))
        pending = Marks()
    }

    private fun close() {
        pending = Marks()
        val scope = scopes.removeLastOrNull() ?: return
        if (!scope.hasTests) return
        scope.marks?.let { covered += it.codes }
        scopes.lastOrNull()?.hasTests = true
    }

    private fun annotation(at: Token) {
        val label = at.glued && tokens.getOrNull(index - 2)?.kind == TokenKind.WORD
        if (label) {
            index++
            return
        }
        val name = qualifiedName()
        val arguments = arguments()
        when (name) {
            "Test" -> pending.test = true
            "Ignore" -> pending.ignored = true
            "Covers" -> pending.codes += literalCodes(arguments)
        }
    }

    /** `@org.junit.Test` ve `@get:Rule` biçimlerinde son adı verir. */
    private fun qualifiedName(): String? {
        var name = nextWord()
        while (name != null && tokens.getOrNull(index)?.text in setOf(".", ":")) {
            index++
            name = nextWord()
        }
        return name
    }

    private fun nextWord(): String? {
        val token = tokens.getOrNull(index)?.takeIf { it.kind == TokenKind.WORD } ?: return null
        index++
        return token.text
    }

    private fun arguments(): List<Token> {
        if (tokens.getOrNull(index)?.text != "(") return emptyList()
        val start = ++index
        var depth = 1
        while (depth > 0 && index < tokens.size) {
            val token = tokens[index++]
            if (token.kind != TokenKind.SYMBOL) continue
            if (token.text == "(") depth++
            if (token.text == ")") depth--
        }
        return tokens.subList(start, index - 1)
    }

    private fun literalCodes(arguments: List<Token>): List<String> {
        val codes = arguments.filter { it.kind == TokenKind.STRING }.map { it.text }
        require(codes.isNotEmpty()) { "$file: Covers kodları düz yazı olarak verilmeli" }
        return codes
    }
}
