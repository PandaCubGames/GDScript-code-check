package com.pandacubgames.gdcodecheck.ide

import com.intellij.testFramework.fixtures.BasePlatformTestCase
import com.pandacubgames.gdcodecheck.report.GdComplexityToolWindowFactory
import kotlinx.coroutines.runBlocking

/** The tool window is offered only where there is GDScript to report on. */
class GdComplexityToolWindowAvailabilityTest : BasePlatformTestCase() {

    // The check waits for a background read action, so the test must not hold the UI thread.
    override fun runInDispatchThread(): Boolean = false

    private fun isOffered() = runBlocking { GdComplexityToolWindowFactory().isApplicableAsync(project) }

    fun testNotOfferedWithoutGdScriptFiles() {
        myFixture.addFileToProject("Program.cs", "class Program {}")
        assertFalse(isOffered())
    }

    fun testOfferedWhenTheProjectHasGdScriptFiles() {
        myFixture.addFileToProject("scripts/player.gd", "func f(): pass\n")
        assertTrue(isOffered())
    }
}
