package com.pandacubgames.gdcodecheck.settings

import com.intellij.openapi.options.BoundConfigurable
import com.intellij.openapi.ui.DialogPanel
import com.intellij.ui.ColoredListCellRenderer
import com.intellij.ui.dsl.builder.bindItem
import com.intellij.ui.dsl.builder.bindSelected
import com.intellij.ui.dsl.builder.panel
import com.intellij.ui.dsl.builder.toNullableProperty
import com.pandacubgames.gdcodecheck.analysis.Rank
import com.pandacubgames.gdcodecheck.codevision.GdComplexityCodeVisionProvider
import javax.swing.JList

class GdCodeCheckConfigurable : BoundConfigurable("GDScript Code Check") {

    override fun createPanel(): DialogPanel {
        val state = GdCodeCheckSettings.getInstance().state
        return panel {
            group("Complexity Hints") {
                row {
                    checkBox("Show above functions").bindSelected(state::showFunctions)
                }
                row {
                    checkBox("Show above inner classes").bindSelected(state::showClasses)
                        .comment("A class is scored by the average complexity of its methods.")
                }
                row("Show starting from rank:") {
                    comboBox(Rank.entries, RankRenderer())
                        .bindItem(state::minimumRank.toNullableProperty())
                        .comment("Hides the hint for blocks that rank better than this.")
                }
            }
            row {
                comment(
                    "Scores and ranks are the ones <code>gdradon cc</code> from GDScript Toolkit reports. " +
                        "Whether the hints are shown at all, and above or beside the code, follows the " +
                        "IDE's own Code Vision settings. " +
                        "The limit for the complexity warning is an option of the inspection " +
                        "<i>GDScript | Function is too complex</i>."
                )
            }
        }
    }

    override fun apply() {
        super.apply()
        GdComplexityCodeVisionProvider.refreshAllEditors()
    }

    private class RankRenderer : ColoredListCellRenderer<Rank>() {
        override fun customizeCellRenderer(list: JList<out Rank>, value: Rank?, index: Int, selected: Boolean, hasFocus: Boolean) {
            if (value == null) return
            val range = value.maxComplexity?.let { "${value.minComplexity}-$it" } ?: "${value.minComplexity}+"
            append("${value.name} ($range): ${value.description}")
        }
    }
}
