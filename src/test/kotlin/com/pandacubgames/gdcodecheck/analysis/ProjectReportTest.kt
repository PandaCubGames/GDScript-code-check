package com.pandacubgames.gdcodecheck.analysis

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ProjectReportTest {

    /** A script with one function per given complexity. */
    private fun script(path: String, vararg complexities: Int): ScriptReport {
        val code = complexities.withIndex().joinToString("\n") { (index, complexity) ->
            "func f$index(a):\n" + (1 until complexity).joinToString("") { "\tif a == $it: pass\n" } + "\tpass\n"
        }
        return ScriptReport(path, GdComplexityAnalyzer.analyze(code))
    }

    @Test
    fun `a script takes the letter of its worst function`() {
        val script = script("player.gd", 2, 23, 7)
        assertEquals("f1", script.worstBlock?.name)
        assertEquals(Rank.D, script.rank)
    }

    @Test
    fun `an inner class can be the worst block`() {
        val code = "func simple(): pass\n\nclass Heavy:\n\tfunc only(a):\n" + (1..12).joinToString("") { "\t\tif a == $it: pass\n" }
        val script = ScriptReport("heavy.gd", GdComplexityAnalyzer.analyze(code))
        // One method of complexity 13: the class scores 14 and outranks it.
        assertEquals("Heavy", script.worstBlock?.name)
        assertEquals(Rank.C, script.rank)
    }

    @Test
    fun `a script without functions has no letter and is never listed`() {
        val constants = ScriptReport("constants.gd", GdComplexityAnalyzer.analyze("extends Node\nconst SPEED = 3\n"))
        assertNull(constants.worstBlock)
        assertNull(constants.rank)
        assertTrue(ProjectReport(listOf(constants)).atOrWorse(Rank.A).isEmpty())
    }

    @Test
    fun `picking a letter lists that letter and worse`() {
        val report = ProjectReport(
            listOf(script("a.gd", 3), script("b.gd", 8), script("c.gd", 15), script("d.gd", 25), script("f.gd", 50))
        )
        val listed = Rank.entries.associateWith { rank -> report.atOrWorse(rank).map { it.path } }
        assertEquals(
            mapOf(
                Rank.A to listOf("f.gd", "d.gd", "c.gd", "b.gd", "a.gd"),
                Rank.B to listOf("f.gd", "d.gd", "c.gd", "b.gd"),
                Rank.C to listOf("f.gd", "d.gd", "c.gd"),
                Rank.D to listOf("f.gd", "d.gd"),
                Rank.E to listOf("f.gd"),
                Rank.F to listOf("f.gd"),
            ),
            listed,
        )
    }

    @Test
    fun `scripts are listed worst first and by path when equal`() {
        val report = ProjectReport(listOf(script("zeta.gd", 12), script("alpha.gd", 12), script("mid.gd", 30), script("low.gd", 11)))
        assertEquals(listOf("mid.gd", "alpha.gd", "zeta.gd", "low.gd"), report.atOrWorse(Rank.C).map { it.path })
    }

    @Test
    fun `the blocks of a script are filtered by the same letter, most complex first`() {
        val script = script("player.gd", 2, 23, 7, 12)
        assertEquals(listOf("f1", "f3"), script.blocksAtOrWorse(Rank.C).map { it.name })
        assertEquals(listOf("f1", "f3", "f2", "f0"), script.blocksAtOrWorse(Rank.A).map { it.name })
    }

    @Test
    fun `addons are recognised by their folder`() {
        assertTrue(script("addons/gut/gut.gd", 1).isAddon)
        assertTrue(script("game/addons/dialogue/runner.gd", 1).isAddon)
        assertFalse(script("addons.gd", 1).isAddon)
        assertFalse(script("src/addons_loader.gd", 1).isAddon)

        val report = ProjectReport(listOf(script("addons/gut/gut.gd", 40), script("player.gd", 3)))
        assertEquals(listOf("player.gd"), report.withoutAddons().scripts.map { it.path })
    }
}
