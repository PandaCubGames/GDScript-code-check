package com.pandacubgames.gdcodecheck.ide

import com.intellij.testFramework.fixtures.BasePlatformTestCase
import com.pandacubgames.gdcodecheck.analysis.GdComplexityAnalyzer
import com.pandacubgames.gdcodecheck.codevision.ComplexityBreakdownPopup

/** The content of the popup that opens from a hint. */
class ComplexityBreakdownTest : BasePlatformTestCase() {

    private val code = """
        func pick(values):
        	for value in values:
        		if value:
        			return value
        	return null

        class Stack:
        	func push(item):
        		if item == null: return
        	func size():
        		return 0

        class Marker:
        	pass
    """.trimIndent()

    private val report = GdComplexityAnalyzer.analyze(code)

    private fun rows(name: String) =
        ComplexityBreakdownPopup.rowsFor(report.allBlocks.single { it.name == name }).map { "${it.label} | ${it.detail}" }

    private fun title(name: String) = ComplexityBreakdownPopup.titleFor(report.allBlocks.single { it.name == name })

    fun testFunctionBreakdownHasOneRowPerPoint() {
        assertEquals("pick: complexity A (3)", title("pick"))
        assertEquals(listOf("func pick | line 1", "for | line 2", "if | line 3"), rows("pick"))
    }

    fun testRowsPointAtTheCodeTheyDescribe() {
        val function = report.functions.single()
        val targets = ComplexityBreakdownPopup.rowsFor(function).map { code.substring(it.offset).substringBefore(' ').substringBefore('(') }
        assertEquals(listOf("pick", "for", "if"), targets)
    }

    fun testClassBreakdownListsItsMethods() {
        assertEquals("Stack: complexity A (3), average of 2 methods plus 1", title("Stack"))
        assertEquals(listOf("func push | A (2)", "func size | A (1)"), rows("Stack"))
    }

    fun testClassWithoutMethods() {
        assertEquals("Marker: complexity A (1), no methods", title("Marker"))
        assertEquals(listOf("class Marker | line 13"), rows("Marker"))
    }
}
