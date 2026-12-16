package com.pandacubgames.gdcodecheck.analysis

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * What [GdradonParityTest] cannot cover: results gdradon does not print (decision points, nested
 * classes) and text gdradon refuses to parse.
 */
class GdComplexityAnalyzerTest {

    private fun analyze(code: String) = GdComplexityAnalyzer.analyze(code.trimIndent().replace("    ", "\t"))

    @Test
    fun `rank boundaries are radon's`() {
        val expected = mapOf(
            0 to Rank.A, 1 to Rank.A, 5 to Rank.A, 6 to Rank.B, 10 to Rank.B, 11 to Rank.C, 20 to Rank.C,
            21 to Rank.D, 30 to Rank.D, 31 to Rank.E, 40 to Rank.E, 41 to Rank.F, 500 to Rank.F,
        )
        assertEquals(expected, expected.keys.associateWith(Rank::of))
    }

    @Test
    fun `decision points record what adds to the score and where`() {
        val function = analyze(
            """
            func pick(values, mode):
                for value in values:
                    if value == null:
                        continue
                    elif value is String:
                        return value
                while mode > 0:
                    mode -= 1
                match mode:
                    0:
                        return "zero"
                    _:
                        return "other"
            """
        ).functions.single()

        assertEquals(
            listOf(
                DecisionKind.FOR to 2, DecisionKind.IF to 3, DecisionKind.ELIF to 5, DecisionKind.WHILE to 7,
                DecisionKind.MATCH to 9, DecisionKind.MATCH_BRANCH to 10, DecisionKind.MATCH_BRANCH to 12,
            ),
            function.decisionPoints.map { it.kind to it.line },
        )
        assertEquals(8, function.complexity)
        assertEquals(Rank.B, function.rank)
    }

    @Test
    fun `offsets point at the declaration and at its name`() {
        val code = "extends Node\n\n@rpc static func jump(height):\n\tif height: pass\n"
        val function = GdComplexityAnalyzer.analyze(code).functions.single()

        assertEquals("static func jump", code.substring(function.offset, function.nameEndOffset))
        assertEquals("jump", code.substring(function.nameOffset, function.nameEndOffset))
        assertEquals(3, function.line)
        assertEquals(5, function.column)
        val branch = function.decisionPoints.single()
        assertEquals("if", code.substring(branch.offset, branch.endOffset))
    }

    @Test
    fun `classes nested in inner classes are scored too`() {
        val report = analyze(
            """
            class Outer:
                func a():
                    if 1: pass
                class Inner:
                    func b():
                        for i in 3: pass
                    func c():
                        pass
            """
        )
        val outer = report.classes.single()
        val inner = outer.innerClasses.single()

        assertEquals(listOf("a"), outer.methods.map { it.name })
        assertEquals(listOf("b", "c"), inner.methods.map { it.name })
        assertEquals("Inner", inner.methods.first().className)
        // (1 + 2 + 1) / 2 methods, plus 1 for having several methods
        assertEquals(3, inner.complexity)
        assertEquals(listOf("Outer", "a", "Inner", "b", "c"), report.allBlocks.map { it.name })
        // gdradon itself stops at the first level of classes
        assertEquals(listOf("Outer", "a"), report.gdradonBlocks.map { it.name })
    }

    @Test
    fun `script level functions have no class name`() {
        assertNull(analyze("func f(): pass").functions.single().className)
    }

    @Test
    fun `empty and blank text give an empty report`() {
        assertTrue(GdComplexityAnalyzer.analyze("").allBlocks.isEmpty())
        assertTrue(GdComplexityAnalyzer.analyze("\n\n# only a comment\n\t\n").allBlocks.isEmpty())
    }

    @Test
    fun `a function being typed does not disturb its neighbours`() {
        val report = analyze(
            """
            func before():
                if 1:
                    pass

            func half_typed(a, b

            func after():
                while 1:
                    pass
            """
        )
        assertEquals(listOf("before" to 2), report.functions.take(1).map { it.name to it.complexity })
    }

    @Test
    fun `a header without its colon is scored as far as it goes`() {
        val report = analyze(
            """
            func broken()
                if 1:
                    pass

            func intact():
                if 1:
                    pass
                for i in
                if 2:
                    pass
            """
        )
        assertEquals(listOf("broken" to 1, "intact" to 4), report.functions.map { it.name to it.complexity })
    }

    @Test
    fun `unbalanced brackets and unterminated strings never throw`() {
        val snippets = listOf(
            "func f():\n\tvar a = [1, 2\n\tif a: pass\n",
            "func f():\n\tprint(\"unterminated\n\tif a: pass\n",
            "func f():\n\treturn 1))))]]}}\n\nfunc g():\n\tif 1: pass\n",
            "func f(:\n",
            "func",
            "static",
            "class",
            "@",
            "@export",
            "@export(",
            "match",
            "\tif x:",
            "func f(): \\",
            "\"\"\"",
            "'",
            "for",
            "if:",
            ":",
            "func f():\n\tmatch x:\n",
            "func f():\n\tmatch x:\n\t\t",
            "class A:\n\tfunc",
        )
        for (snippet in snippets) {
            GdComplexityAnalyzer.analyze(snippet)
            GdComplexityAnalyzer.analyze(snippet.replace("\n", "\r\n"))
        }
    }

    @Test
    fun `closing brackets without openers do not hide later functions`() {
        val report = GdComplexityAnalyzer.analyze("func f():\n\treturn 1))\n\nfunc g():\n\tif 1: pass\n")
        assertEquals(listOf("f" to 1, "g" to 2), report.functions.map { it.name to it.complexity })
    }

    @Test
    fun `windows line endings give the same result`() {
        val code = "func f(a):\n\tif a:\n\t\treturn 1\n\tmatch a:\n\t\t1: pass\n\t\t_: pass\n"
        val unix = GdComplexityAnalyzer.analyze(code).functions.single()
        val windows = GdComplexityAnalyzer.analyze(code.replace("\n", "\r\n")).functions.single()
        assertEquals(unix.complexity, windows.complexity)
        assertEquals(unix.decisionPoints.map { it.line }, windows.decisionPoints.map { it.line })
    }
}
