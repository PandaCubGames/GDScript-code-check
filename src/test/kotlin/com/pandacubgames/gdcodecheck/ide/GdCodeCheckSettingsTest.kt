package com.pandacubgames.gdcodecheck.ide

import com.intellij.openapi.ui.ComboBox
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import com.intellij.util.ui.UIUtil
import com.intellij.util.xmlb.XmlSerializer
import com.pandacubgames.gdcodecheck.analysis.Rank
import com.pandacubgames.gdcodecheck.settings.GdCodeCheckConfigurable
import com.pandacubgames.gdcodecheck.settings.GdCodeCheckSettings
import javax.swing.JCheckBox
import javax.swing.JComponent

class GdCodeCheckSettingsTest : BasePlatformTestCase() {

    private val state get() = GdCodeCheckSettings.getInstance().state

    override fun tearDown() {
        try {
            state.showFunctions = true
            state.showClasses = true
            state.minimumRank = Rank.A
        } finally {
            super.tearDown()
        }
    }

    fun testSettingsPageShowsAndStoresTheSettings() {
        val configurable = GdCodeCheckConfigurable()
        val component = configurable.createComponent()
        try {
            configurable.reset()
            assertFalse(configurable.isModified)
            assertTrue(checkBox(component, "Show above functions").isSelected)
            assertEquals(Rank.A, rankComboBox(component).selectedItem)

            checkBox(component, "Show above inner classes").isSelected = false
            rankComboBox(component).selectedItem = Rank.C
            assertTrue(configurable.isModified)

            configurable.apply()
            assertFalse(configurable.isModified)
            assertTrue(state.showFunctions)
            assertFalse(state.showClasses)
            assertEquals(Rank.C, state.minimumRank)
        } finally {
            configurable.disposeUIResources()
        }
    }

    fun testSettingsSurviveBeingSavedAndLoaded() {
        state.showClasses = false
        state.minimumRank = Rank.D

        val saved = XmlSerializer.serialize(state)
        val loaded = XmlSerializer.deserialize(saved, GdCodeCheckSettings.State::class.java)

        assertFalse(loaded.showClasses)
        assertTrue(loaded.showFunctions)
        assertEquals(Rank.D, loaded.minimumRank)
        // The rank is stored once, by name.
        assertEquals(listOf("minimumRankName", "showClasses"), saved.children.map { it.getAttributeValue("name") }.sorted())
    }

    fun testUnknownStoredRankFallsBackToShowingEverything() {
        state.minimumRankName = "Z"
        assertEquals(Rank.A, state.minimumRank)
    }

    private fun checkBox(root: JComponent, text: String): JCheckBox =
        UIUtil.findComponentsOfType(root, JCheckBox::class.java).single { it.text == text }

    private fun rankComboBox(root: JComponent): ComboBox<*> =
        UIUtil.findComponentsOfType(root, ComboBox::class.java).single()
}
