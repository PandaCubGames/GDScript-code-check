package com.pandacubgames.gdcodecheck.analysis

internal enum class TokenType { NAME, NUMBER, STRING, PUNCT }

/**
 * @property depth bracket nesting of the token; an opening bracket and its closing bracket carry
 *   the depth of the code around them
 */
internal class Token(val type: TokenType, val start: Int, val end: Int, val depth: Int)

/**
 * A statement line as GDScript sees it: physical lines joined across brackets, `\` continuations
 * and multi-line strings.
 *
 * @property indent width of the leading whitespace of the first physical line
 */
internal class LogicalLine(val indent: Int, val tokens: List<Token>)

/**
 * Splits GDScript source into [LogicalLine]s. It never fails: text that is not valid GDScript
 * (which is the normal state of a file being typed) still produces lines.
 */
internal class GdLexer(private val text: CharSequence) {
    private var pos = 0
    private val length = text.length

    fun lines(): List<LogicalLine> {
        val result = ArrayList<LogicalLine>()
        while (pos < length) {
            val indent = skipIndent()
            if (pos >= length) break
            val c = text[pos]
            if (c == '\n' || c == '\r') {
                pos++
                continue
            }
            if (c == '#') {
                skipComment()
                continue
            }
            val tokens = lexLine()
            if (tokens.isNotEmpty()) result += LogicalLine(indent, tokens)
        }
        return result
    }

    private fun skipIndent(): Int {
        var indent = 0
        while (pos < length) {
            when (text[pos]) {
                ' ' -> indent++
                '\t' -> indent += TAB_WIDTH
                '\u000C' -> {}
                else -> return indent
            }
            pos++
        }
        return indent
    }

    private fun skipComment() {
        while (pos < length && text[pos] != '\n') pos++
    }

    /** Lexes from the first token of a line to the newline that ends the statement. */
    private fun lexLine(): List<Token> {
        val tokens = ArrayList<Token>()
        var depth = 0
        while (pos < length) {
            val c = text[pos]
            when {
                c == '\n' -> {
                    pos++
                    if (depth == 0) return tokens
                }
                c == ' ' || c == '\t' || c == '\r' || c == '\u000C' -> pos++
                c == '#' -> skipComment()
                c == '\\' -> {
                    // A line continuation swallows the newline; a stray backslash is skipped.
                    pos++
                    while (pos < length && (text[pos] == ' ' || text[pos] == '\t' || text[pos] == '\r')) pos++
                    if (pos < length && text[pos] == '\n') pos++
                }
                c == '"' || c == '\'' -> {
                    val start = pos
                    skipString(c)
                    tokens += Token(TokenType.STRING, start, pos, depth)
                }
                c.isDigit() -> {
                    val start = pos
                    while (pos < length && (text[pos].isLetterOrDigit() || text[pos] == '_' || text[pos] == '.')) pos++
                    tokens += Token(TokenType.NUMBER, start, pos, depth)
                }
                isNameStart(c) -> {
                    val start = pos
                    while (pos < length && isNamePart(text[pos])) pos++
                    tokens += Token(TokenType.NAME, start, pos, depth)
                }
                c == '(' || c == '[' || c == '{' -> {
                    tokens += Token(TokenType.PUNCT, pos, pos + 1, depth)
                    depth++
                    pos++
                }
                c == ')' || c == ']' || c == '}' -> {
                    if (depth > 0) depth--
                    tokens += Token(TokenType.PUNCT, pos, pos + 1, depth)
                    pos++
                }
                c == ':' && pos + 1 < length && text[pos + 1] == '=' -> {
                    tokens += Token(TokenType.PUNCT, pos, pos + 2, depth)
                    pos += 2
                }
                else -> {
                    tokens += Token(TokenType.PUNCT, pos, pos + 1, depth)
                    pos++
                }
            }
        }
        return tokens
    }

    private fun skipString(quote: Char) {
        val triple = pos + 2 < length && text[pos + 1] == quote && text[pos + 2] == quote
        pos += if (triple) 3 else 1
        while (pos < length) {
            val c = text[pos]
            when {
                c == '\\' -> pos += 2
                c != quote -> pos++
                !triple -> {
                    pos++
                    return
                }
                pos + 2 < length && text[pos + 1] == quote && text[pos + 2] == quote -> {
                    pos += 3
                    return
                }
                else -> pos++
            }
        }
        pos = length
    }

    private fun isNameStart(c: Char) = c == '_' || c.isLetter()

    private fun isNamePart(c: Char) = c == '_' || c.isLetterOrDigit()

    private companion object {
        /** Godot counts a tab as four columns when it compares indentation. */
        const val TAB_WIDTH = 4
    }
}
