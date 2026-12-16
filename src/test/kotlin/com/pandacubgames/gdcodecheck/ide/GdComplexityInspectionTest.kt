package com.pandacubgames.gdcodecheck.ide

import com.intellij.lang.annotation.HighlightSeverity
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import com.pandacubgames.gdcodecheck.inspection.GdComplexityInspection

class GdComplexityInspectionTest : BasePlatformTestCase() {

    private fun script(branches: Int) = buildString {
        append("func calm(a):\n\tif a: pass\n\n")
        append("func busy(a):\n")
        repeat(branches) { append("\tif a == $it: pass\n") }
    }

    /** The warnings of the inspection as `highlighted text -> message`. */
    private fun warnings(fileName: String, text: String, inspection: GdComplexityInspection): List<Pair<String, String>> {
        myFixture.configureByText(fileName, text)
        myFixture.enableInspections(inspection)
        return myFixture.doHighlighting(HighlightSeverity.WEAK_WARNING)
            .filter { it.description?.contains("cyclomatic complexity") == true }
            .map { it.text to it.description }
    }

    fun testFunctionAboveTheLimitIsReportedOnItsName() {
        assertEquals(
            listOf("busy" to "Function 'busy' has cyclomatic complexity 11 (rank C), above the limit of 10"),
            warnings("script.gd", script(branches = 10), GdComplexityInspection()),
        )
    }

    fun testFunctionAtTheLimitIsNotReported() {
        assertEmpty(warnings("script.gd", script(branches = 9), GdComplexityInspection()))
    }

    fun testLimitIsConfigurable() {
        val strict = GdComplexityInspection().apply { maxComplexity = 1 }
        assertEquals(listOf("calm", "busy"), warnings("script.gd", script(branches = 3), strict).map { it.first })
    }

    fun testOtherFileTypesAreIgnored() {
        assertEmpty(warnings("script.txt", script(branches = 30), GdComplexityInspection()))
    }
}
