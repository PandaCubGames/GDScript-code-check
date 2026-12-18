package com.pandacubgames.gdcodecheck.ide

import com.intellij.openapi.command.WriteCommandAction
import com.intellij.openapi.fileEditor.FileEditorManager
import com.intellij.openapi.wm.ToolWindowEP
import com.intellij.testFramework.PlatformTestUtil
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import com.pandacubgames.gdcodecheck.analysis.Rank
import com.pandacubgames.gdcodecheck.report.GdComplexityPanel
import com.pandacubgames.gdcodecheck.report.GdComplexityScanner
import com.pandacubgames.gdcodecheck.report.GdComplexityToolWindowFactory

/** The project-wide report: what the scanner finds and what the tool window does with it. */
class GdComplexityReportTest : BasePlatformTestCase() {

    private fun function(name: String, complexity: Int) =
        "func $name(a):\n" + (1 until complexity).joinToString("") { "\tif a == $it: pass\n" } + "\tpass\n"

    private fun addScripts() {
        myFixture.addFileToProject("player.gd", function("move", 12) + "\n" + function("idle", 1))
        myFixture.addFileToProject("enemies/boss.gd", function("attack", 25))
        myFixture.addFileToProject("ui/menu.gd", function("open", 3))
        myFixture.addFileToProject("addons/gut/gut.gd", function("run", 45))
        myFixture.addFileToProject("constants.gd", "extends Node\nconst SPEED = 3\n")
        myFixture.addFileToProject("notes.txt", function("not_gdscript", 30))
        myFixture.addFileToProject("tool.py", "def f():\n    if a: pass\n")
    }

    // The test runs on the UI thread, which may read without a read action of its own.
    private fun scan(): GdComplexityScanner.Result = GdComplexityScanner.scan(project)

    private fun scannedPanel(): GdComplexityPanel {
        val panel = GdComplexityPanel(project, testRootDisposable)
        PlatformTestUtil.waitForPromise(panel.refresh())
        return panel
    }

    private fun GdComplexityPanel.shown() = view.rows.map { "${it.label} ${it.detail}" }

    fun testScannerFindsEveryGdScriptFileAndNothingElse() {
        addScripts()
        val scripts = scan().report.scripts
        assertEquals(
            listOf("addons/gut/gut.gd F", "constants.gd null", "enemies/boss.gd D", "player.gd C", "ui/menu.gd A"),
            scripts.map { "${it.path} ${it.rank}" },
        )
    }

    fun testScannerScoresUnsavedEditorText() {
        myFixture.configureByText("live.gd", function("edited", 2))
        assertEquals(2, scan().report.scripts.single().worstBlock?.complexity)

        WriteCommandAction.runWriteCommandAction(project) {
            myFixture.editor.document.setText(function("edited", 14))
        }
        val script = scan().report.scripts.single()
        assertEquals(14, script.worstBlock?.complexity)
        assertEquals(Rank.C, script.rank)
    }

    fun testPanelListsScriptsAtTheChosenLetterOrWorse() {
        addScripts()
        val panel = scannedPanel()
        panel.selectRank(Rank.A)
        panel.showAddons(true)
        assertEquals(listOf("addons/gut/gut.gd F (45)", "enemies/boss.gd D (25)", "player.gd C (12)", "ui/menu.gd A (3)"), panel.shown())
        assertEquals("5 scripts scanned \u00b7 4 at A or worse", panel.view.summary)
        assertEquals(4, panel.shownScriptCount)

        panel.selectRank(Rank.D)
        assertEquals(listOf("addons/gut/gut.gd F (45)", "enemies/boss.gd D (25)"), panel.shown())
        assertEquals(2, panel.shownScriptCount)

        panel.showAddons(false)
        assertEquals(listOf("enemies/boss.gd D (25)"), panel.shown())
        assertEquals("4 scripts scanned \u00b7 1 at D or worse", panel.view.summary)

        panel.selectRank(Rank.E)
        assertEmpty(panel.shown())
        assertEquals("No script at E or worse", panel.view.emptyText)
    }

    fun testPanelRemembersTheFilterForTheProject() {
        addScripts()
        val first = scannedPanel()
        first.selectRank(Rank.C)
        first.showAddons(false)

        val reopened = scannedPanel()
        assertEquals(Rank.C, reopened.view.rank)
        assertEquals(listOf("enemies/boss.gd D (25)", "player.gd C (12)"), reopened.shown())

        reopened.selectRank(Rank.A)
        reopened.showAddons(true)
    }

    fun testRefreshPicksUpChanges() {
        addScripts()
        val panel = scannedPanel()
        panel.selectRank(Rank.F)
        panel.showAddons(false)
        assertEmpty(panel.shown())

        myFixture.addFileToProject("levels/generator.gd", function("build", 60))
        PlatformTestUtil.waitForPromise(panel.refresh())
        assertEquals(listOf("levels/generator.gd F (60)"), panel.shown())

        panel.selectRank(Rank.A)
        panel.showAddons(true)
    }

    fun testOpeningARowPutsTheCaretOnTheFunction() {
        addScripts()
        val panel = scannedPanel()
        panel.selectRank(Rank.A)
        val row = panel.view.rows.single { it.label == "player.gd" }
        val idle = row.blocks.single { it.label == "func idle" }

        assertTrue(panel.open(idle.script, idle.block))

        val editor = FileEditorManager.getInstance(project).selectedTextEditor!!
        assertEquals("player.gd", editor.virtualFile?.name)
        assertEquals("idle", editor.document.text.substring(editor.caretModel.offset).substringBefore('('))
    }

    fun testEmptyProject() {
        myFixture.addFileToProject("notes.txt", "nothing to see")
        val panel = scannedPanel()
        assertEmpty(panel.shown())
        assertEquals("No GDScript files", panel.view.summary)
        assertEquals("No GDScript files in this project", panel.view.emptyText)
    }

    fun testToolWindowIsRegisteredWithItsIcons() {
        val bean = ToolWindowEP.EP_NAME.extensionList.single { it.id == "GDScript Complexity" }
        assertEquals(GdComplexityToolWindowFactory::class.java.name, bean.factoryClass)
        assertEquals("bottom", bean.anchor)
        for (variant in listOf("", "_dark", "@20x20", "@20x20_dark")) {
            assertNotNull("icon$variant", javaClass.getResource("/icons/complexityToolWindow$variant.svg"))
        }
        assertEquals("/icons/complexityToolWindow.svg", bean.icon)
    }
}
