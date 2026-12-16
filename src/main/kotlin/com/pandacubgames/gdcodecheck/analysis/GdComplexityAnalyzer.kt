package com.pandacubgames.gdcodecheck.analysis

/**
 * Computes the cyclomatic complexity of the functions and inner classes of a GDScript file,
 * producing the same numbers as `gdradon cc` from GDScript Toolkit.
 *
 * gdradon translates GDScript to a Python skeleton and lets radon score it. In that translation
 * every expression becomes the constant `1`, so the score depends on statements alone:
 *
 * - a function starts at 1;
 * - `if`, `elif`, `while` and `for` add 1 each;
 * - `match` adds 1, and so does every one of its branches, `_` included;
 * - `else`, `and`/`or`, the ternary `if` and everything inside a lambda add nothing;
 * - property getters and setters are not scored.
 *
 * Unlike gdradon, which needs a file that parses, the analyzer accepts any text and scores
 * what it recognises, so that hints stay in place while a file is being edited.
 */
object GdComplexityAnalyzer {

    fun analyze(text: CharSequence): FileReport {
        val lines = GdLexer(text).lines()
        if (lines.isEmpty()) return FileReport.EMPTY
        return Parser(text, lines).parse()
    }

    private enum class FrameKind { FILE, CLASS, FUNCTION, BLOCK, MATCH, OPAQUE }

    /**
     * An open indentation block.
     *
     * @property indent indentation of the line that opened the block; the block ends at the first
     *   line indented no deeper than that
     */
    private class Frame(
        val kind: FrameKind,
        val indent: Int,
        val cls: ClassBuilder? = null,
        val function: FunctionBuilder? = null,
    )

    private class FunctionBuilder(val name: String, val offset: Int, val nameToken: Token, val className: String?) {
        val decisionPoints = ArrayList<DecisionPoint>()
    }

    private class ClassBuilder(val name: String, val offset: Int, val nameToken: Token?) {
        val functions = ArrayList<FunctionBuilder>()
        val classes = ArrayList<ClassBuilder>()
    }

    private class Parser(private val text: CharSequence, private val lines: List<LogicalLine>) {
        private val lineStarts = computeLineStarts(text)
        private val root = ClassBuilder("", 0, null)
        private val stack = ArrayList<Frame>()

        fun parse(): FileReport {
            stack += Frame(FrameKind.FILE, -1, cls = root)
            for (line in lines) {
                while (stack.size > 1 && stack.last().indent >= line.indent) stack.removeLast()
                // The body of a lambda or of a property is not scored.
                if (stack.last().kind == FrameKind.OPAQUE) continue
                parseStatement(line, 0)
            }
            return FileReport(root.functions.map(::build), root.classes.map(::build))
        }

        /** Parses the statement that starts at token [start] of [line]. */
        private fun parseStatement(line: LogicalLine, start: Int) {
            val tokens = line.tokens
            val i = skipAnnotations(tokens, start)
            if (i >= tokens.size) return
            val first = tokens[i]
            val top = stack.last()

            if (top.kind == FrameKind.MATCH) {
                // Directly inside `match` every line is a branch: `pattern:` or `pattern when guard:`.
                val colon = findColon(tokens, i)
                val patternEnd = if (colon >= 0) tokens[colon].start else tokens.last().end
                addDecision(DecisionKind.MATCH_BRANCH, first.start, patternEnd)
                openBlock(line, colon, Frame(FrameKind.BLOCK, line.indent))
                return
            }

            val inClassBody = top.kind == FrameKind.FILE || top.kind == FrameKind.CLASS
            if (first.type == TokenType.NAME) {
                val next = tokens.getOrNull(i + 1)
                when {
                    inClassBody && first.isName("func") && next?.type == TokenType.NAME ->
                        return parseFunction(line, i, i + 1)

                    inClassBody && first.isName("static") && next.isName("func") &&
                            tokens.getOrNull(i + 2)?.type == TokenType.NAME ->
                        return parseFunction(line, i, i + 2)

                    inClassBody && first.isName("class") && next?.type == TokenType.NAME -> {
                        val cls = ClassBuilder(next.text(), first.start, next)
                        top.cls!!.classes += cls
                        return openBlock(line, findColon(tokens, i), Frame(FrameKind.CLASS, line.indent, cls = cls))
                    }

                    first.isName("if") -> return parseBranch(line, i, DecisionKind.IF, findColon(tokens, i))
                    first.isName("elif") -> return parseBranch(line, i, DecisionKind.ELIF, findColon(tokens, i))
                    first.isName("while") -> return parseBranch(line, i, DecisionKind.WHILE, findColon(tokens, i))
                    first.isName("for") -> {
                        // `for i: int in range(3):` has a type hint colon before `in`.
                        val inKeyword = (i + 1 until tokens.size).firstOrNull {
                            tokens[it].depth == first.depth && tokens[it].isName("in")
                        }
                        return parseBranch(line, i, DecisionKind.FOR, findColon(tokens, inKeyword ?: i))
                    }

                    first.isName("else") && next.isPunct(":") ->
                        return openBlock(line, i + 1, Frame(FrameKind.BLOCK, line.indent))

                    first.isName("match") && tokens.last().isPunct(":") && tokens.last().depth == first.depth -> {
                        addDecision(DecisionKind.MATCH, first.start, first.end)
                        stack += Frame(FrameKind.MATCH, line.indent)
                        return
                    }
                }
            }

            // Anything else is a simple statement. One that ends with a colon opens the body of
            // a lambda (`var f = func():`) or of a property (`var hp: int:`).
            val last = tokens.last()
            if (last.isPunct(":") && last.depth == first.depth) {
                stack += Frame(FrameKind.OPAQUE, line.indent)
            }
        }

        private fun parseFunction(line: LogicalLine, start: Int, nameIndex: Int) {
            val tokens = line.tokens
            val owner = stack.last().cls!!
            val nameToken = tokens[nameIndex]
            val function = FunctionBuilder(
                name = nameToken.text(),
                offset = tokens[start].start,
                nameToken = nameToken,
                className = owner.name.takeIf { owner !== root },
            )
            owner.functions += function
            val colon = findColon(tokens, nameIndex)
            if (colon >= 0) {
                openBlock(line, colon, Frame(FrameKind.FUNCTION, line.indent, function = function))
                return
            }
            // No colon: an abstract function, which has no body. Another declaration may follow
            // it on the same line, as in `@abstract func a(); @abstract func b()`.
            val depth = tokens[start].depth
            val semicolon = (nameIndex + 1 until tokens.size).firstOrNull {
                tokens[it].depth == depth && tokens[it].isPunct(";")
            }
            if (semicolon != null) parseStatement(line, semicolon + 1)
        }

        private fun parseBranch(line: LogicalLine, start: Int, kind: DecisionKind, colon: Int) {
            val keyword = line.tokens[start]
            addDecision(kind, keyword.start, keyword.end)
            openBlock(line, colon, Frame(FrameKind.BLOCK, line.indent))
        }

        /**
         * Opens [frame] for a header whose colon is token [colon], then parses whatever follows the
         * colon on the same line, as in `if done: return`.
         */
        private fun openBlock(line: LogicalLine, colon: Int, frame: Frame) {
            stack += frame
            if (colon >= 0 && colon + 1 < line.tokens.size) parseStatement(line, colon + 1)
        }

        private fun addDecision(kind: DecisionKind, offset: Int, endOffset: Int) {
            val function = enclosingFunction() ?: return
            function.decisionPoints += DecisionPoint(kind, offset, endOffset, lineOf(offset))
        }

        private fun enclosingFunction(): FunctionBuilder? {
            for (index in stack.indices.reversed()) {
                val frame = stack[index]
                when (frame.kind) {
                    FrameKind.FUNCTION -> return frame.function
                    FrameKind.FILE, FrameKind.CLASS -> return null
                    else -> {}
                }
            }
            return null
        }

        /** Skips `@name` and `@name(args)` annotations in front of a statement. */
        private fun skipAnnotations(tokens: List<Token>, start: Int): Int {
            var i = start
            while (i + 1 < tokens.size && tokens[i].isPunct("@") && tokens[i + 1].type == TokenType.NAME) {
                i += 2
                if (i < tokens.size && tokens[i].isPunct("(")) {
                    val depth = tokens[i].depth
                    i++
                    while (i < tokens.size && !(tokens[i].isPunct(")") && tokens[i].depth == depth)) i++
                    i++
                }
            }
            return i
        }

        /**
         * Index of the colon that ends the header starting at token [from], or -1: the first colon
         * that is neither nested in brackets nor the colon of a lambda written in the header, as
         * in `for item in func(): return items:`.
         */
        private fun findColon(tokens: List<Token>, from: Int): Int {
            val depth = tokens[from].depth
            var lambdas = 0
            for (i in from + 1 until tokens.size) {
                val token = tokens[i]
                if (token.depth != depth) continue
                if (token.isName("func")) lambdas++
                else if (token.isPunct(":")) {
                    if (lambdas == 0) return i
                    lambdas--
                }
            }
            return -1
        }

        private fun build(function: FunctionBuilder): FunctionBlock {
            val line = lineOf(function.offset)
            return FunctionBlock(
                name = function.name,
                offset = function.offset,
                nameOffset = function.nameToken.start,
                nameEndOffset = function.nameToken.end,
                line = line,
                column = function.offset - lineStarts[line - 1],
                className = function.className,
                decisionPoints = function.decisionPoints,
            )
        }

        private fun build(cls: ClassBuilder): ClassBlock {
            val line = lineOf(cls.offset)
            return ClassBlock(
                name = cls.name,
                offset = cls.offset,
                nameOffset = cls.nameToken!!.start,
                nameEndOffset = cls.nameToken.end,
                line = line,
                column = cls.offset - lineStarts[line - 1],
                methods = cls.functions.map(::build),
                innerClasses = cls.classes.map(::build),
            )
        }

        /** 1-based line number of [offset]. */
        private fun lineOf(offset: Int): Int {
            val index = lineStarts.binarySearch(offset)
            return if (index >= 0) index + 1 else -index - 1
        }

        private fun Token?.isName(name: String): Boolean =
            this != null && type == TokenType.NAME && matches(name)

        private fun Token?.isPunct(punct: String): Boolean =
            this != null && type == TokenType.PUNCT && matches(punct)

        private fun Token.matches(expected: String): Boolean {
            if (end - start != expected.length) return false
            for (k in expected.indices) if (text[start + k] != expected[k]) return false
            return true
        }

        private fun Token.text(): String = text.subSequence(start, end).toString()
    }

    private fun computeLineStarts(text: CharSequence): IntArray {
        var count = 1
        for (i in text.indices) if (text[i] == '\n') count++
        val starts = IntArray(count)
        var line = 1
        for (i in text.indices) if (text[i] == '\n') starts[line++] = i + 1
        return starts
    }
}
