package com.pandacubgames.gdcodecheck.ide

import com.intellij.testFramework.utils.codeVision.CodeVisionTestCase
import com.pandacubgames.gdcodecheck.analysis.Rank
import com.pandacubgames.gdcodecheck.codevision.GdComplexityCodeVisionProvider
import com.pandacubgames.gdcodecheck.settings.GdCodeCheckSettings

/**
 * Runs the hints through the IDE's own Code Vision machinery, as an editor would.
 * The expected text shows each hint where the IDE drew it.
 */
class GdComplexityCodeVisionTest : CodeVisionTestCase() {

    private val settings get() = GdCodeCheckSettings.getInstance().state

    override fun tearDown() {
        try {
            settings.showFunctions = true
            settings.showClasses = true
            settings.minimumRank = Rank.A
        } finally {
            super.tearDown()
        }
    }

    fun testHintsOnFunctionsAndClasses() = doTest(
        """
        extends Node

        func simple():/*<# [complexity A (1)] #>*/
        	pass

        func branchy(values):/*<# [complexity A (3)] #>*/
        	for value in values:
        		if value:
        			return value
        	return null

        class Inner:/*<# [complexity A (5)] #>*/
        	func method(a):/*<# [complexity A (4)] #>*/
        		match a:
        			1: return "one"
        			_: return "other"
        """
    )

    fun testLambdasAndPropertiesAreNotScored() = doTest(
        """
        var speed: float:
        	get:
        		if speed < 0: return 0.0
        		return speed

        func connect_all(buttons):/*<# [complexity A (2)] #>*/
        	for button in buttons:
        		button.pressed.connect(func():
        			if button.disabled:
        				return
        			print(button)
        		)
        """
    )

    fun testClassHintsCanBeTurnedOff() {
        settings.showClasses = false
        doTest(
            """
            func top():/*<# [complexity A (1)] #>*/
            	pass

            class Inner:
            	func method():/*<# [complexity A (1)] #>*/
            		pass
            """
        )
    }

    fun testFunctionHintsCanBeTurnedOff() {
        settings.showFunctions = false
        doTest(
            """
            func top():
            	pass

            class Inner:/*<# [complexity A (2)] #>*/
            	func method():
            		pass
            """
        )
    }

    fun testMinimumRankHidesSimplerBlocks() {
        settings.minimumRank = Rank.B
        doTest(
            """
            func simple(a):
            	if a: pass

            func busy(a):/*<# [complexity B (6)] #>*/
            	if a == 1: pass
            	if a == 2: pass
            	if a == 3: pass
            	if a == 4: pass
            	if a == 5: pass
            """
        )
    }

    fun testOtherFileTypesGetNoHints() = testProviders(
        "func looks_like_gdscript():\n\tif a: pass\n",
        "notes.txt",
        GdComplexityCodeVisionProvider.ID,
    )

    private fun doTest(expected: String) =
        testProviders(expected.trimIndent() + "\n", "script.gd", GdComplexityCodeVisionProvider.ID)
}
