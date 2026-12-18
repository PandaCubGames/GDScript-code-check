package com.pandacubgames.gdcodecheck.report

import com.pandacubgames.gdcodecheck.analysis.GdComplexityAnalyzer
import com.pandacubgames.gdcodecheck.analysis.ProjectReport
import com.pandacubgames.gdcodecheck.analysis.Rank
import com.pandacubgames.gdcodecheck.analysis.ScriptReport
import org.junit.Assert.assertEquals
import org.junit.Test

/** The text the complexity panel shows. */
class ReportViewTest {

    private fun branches(count: Int, indent: String) = (1..count).joinToString("") { "${indent}if a == $it: pass\n" }

    private val report = ProjectReport(
        listOf(
            ScriptReport(
                "player.gd",
                GdComplexityAnalyzer.analyze(
                    "func move(a):\n${branches(11, "\t")}\nfunc idle():\n\tpass\n\nclass Stats:\n\tfunc total(a):\n${branches(5, "\t\t")}"
                ),
            ),
            ScriptReport("ui/menu.gd", GdComplexityAnalyzer.analyze("func open(a):\n${branches(2, "\t")}")),
            ScriptReport("addons/gut/gut.gd", GdComplexityAnalyzer.analyze("func run(a):\n${branches(44, "\t")}")),
            ScriptReport("constants.gd", GdComplexityAnalyzer.analyze("const SPEED = 3\n")),
        )
    )

    private fun lines(view: ReportView) = view.rows.flatMap { row ->
        listOf("${row.label} | ${row.detail}") + row.blocks.map { "    ${it.label} | ${it.detail}" }
    }

    @Test
    fun `everything with a letter is listed for A`() {
        val view = ReportView(report, Rank.A, showAddons = true)
        assertEquals(
            listOf(
                "addons/gut/gut.gd | F (45)",
                "    func run | F (45) \u00b7 line 1",
                "player.gd | C (12)",
                "    func move | C (12) \u00b7 line 1",
                "    class Stats | B (7) \u00b7 line 17",
                "    func Stats.total | B (6) \u00b7 line 18",
                "    func idle | A (1) \u00b7 line 14",
                "ui/menu.gd | A (3)",
                "    func open | A (3) \u00b7 line 1",
            ),
            lines(view),
        )
        assertEquals("4 scripts scanned \u00b7 3 at A or worse", view.summary)
    }

    @Test
    fun `a stricter letter keeps only the scripts and blocks at that letter or worse`() {
        val view = ReportView(report, Rank.C, showAddons = true)
        assertEquals(
            listOf(
                "addons/gut/gut.gd | F (45)",
                "    func run | F (45) \u00b7 line 1",
                "player.gd | C (12)",
                "    func move | C (12) \u00b7 line 1",
            ),
            lines(view),
        )
        assertEquals("4 scripts scanned \u00b7 2 at C or worse", view.summary)
    }

    @Test
    fun `addons can be left out`() {
        val view = ReportView(report, Rank.C, showAddons = false)
        assertEquals(listOf("player.gd | C (12)", "    func move | C (12) \u00b7 line 1"), lines(view))
        assertEquals("3 scripts scanned \u00b7 1 at C or worse", view.summary)
    }

    @Test
    fun `an empty list says why it is empty`() {
        val nothingThatBad = ReportView(report, Rank.F, showAddons = false)
        assertEquals(emptyList<String>(), lines(nothingThatBad))
        assertEquals("No script at F", nothingThatBad.emptyText)
        assertEquals("3 scripts scanned \u00b7 0 at F", nothingThatBad.summary)

        val noScripts = ReportView(ProjectReport.EMPTY, Rank.A, showAddons = true)
        assertEquals("No GDScript files in this project", noScripts.emptyText)
        assertEquals("No GDScript files", noScripts.summary)
    }

    @Test
    fun `one script is counted in the singular`() {
        val single = ProjectReport(listOf(ScriptReport("a.gd", GdComplexityAnalyzer.analyze("func f(): pass\n"))))
        assertEquals("1 script scanned \u00b7 1 at A or worse", ReportView(single, Rank.A, true).summary)
    }
}
