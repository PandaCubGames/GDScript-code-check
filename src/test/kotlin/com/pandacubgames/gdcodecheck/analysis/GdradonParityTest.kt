package com.pandacubgames.gdcodecheck.analysis

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * Checks the analyzer against what the real `gdradon cc` printed for the same scripts.
 *
 * Every `*.gd` fixture has a `*.gd.expected` file written by `scripts/gdradon_expected.py`.
 * Set the `gdcodecheck.fixtures` system property to run the comparison over another directory.
 */
class GdradonParityTest {

    @Test
    fun `analyzer reports what gdradon reports`() {
        val scripts = fixtureDirectory().walkTopDown()
            .filter { it.isFile && it.extension == "gd" && expectedFile(it).isFile }
            .sortedBy { it.path }
            .toList()
        assertTrue("no fixtures found in ${fixtureDirectory()}", scripts.isNotEmpty())

        val failures = scripts.mapNotNull { script ->
            val expected = expectedFile(script).readLines().filter { it.isNotBlank() }
            val actual = GdComplexityAnalyzer.analyze(script.readText()).gdradonBlocks.map(::format)
            if (expected == actual) null
            else "${script.name}\n  expected:\n${expected.indented()}\n  actual:\n${actual.indented()}"
        }
        assertEquals(
            "${failures.size} of ${scripts.size} scripts differ from gdradon",
            "",
            failures.joinToString("\n"),
        )
    }

    private fun format(block: Block): String =
        "${block.letter} ${block.line}:${block.column} ${block.name} - ${block.rank} (${block.complexity})"

    private fun List<String>.indented(): String = joinToString("\n") { "    $it" }

    private fun expectedFile(script: File) = File(script.path + ".expected")

    private fun fixtureDirectory(): File {
        System.getProperty("gdcodecheck.fixtures")?.let { return File(it) }
        val resource = checkNotNull(javaClass.classLoader.getResource("fixtures")) { "fixtures are not on the classpath" }
        return File(resource.toURI())
    }
}
