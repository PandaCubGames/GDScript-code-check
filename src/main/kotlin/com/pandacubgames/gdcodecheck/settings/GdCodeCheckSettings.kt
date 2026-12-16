package com.pandacubgames.gdcodecheck.settings

import com.intellij.openapi.components.BaseState
import com.intellij.openapi.components.SimplePersistentStateComponent
import com.intellij.openapi.components.State
import com.intellij.openapi.components.Storage
import com.intellij.openapi.components.service
import com.intellij.util.xmlb.annotations.Transient
import com.pandacubgames.gdcodecheck.analysis.Block
import com.pandacubgames.gdcodecheck.analysis.ClassBlock
import com.pandacubgames.gdcodecheck.analysis.FunctionBlock
import com.pandacubgames.gdcodecheck.analysis.Rank

@State(name = "GdScriptCodeCheck", storages = [Storage("gdscript-code-check.xml")])
class GdCodeCheckSettings : SimplePersistentStateComponent<GdCodeCheckSettings.State>(State()) {

    class State : BaseState() {
        var showFunctions by property(true)
        var showClasses by property(true)

        /** Name of the [Rank] from which hints are shown; blocks that rank better get none. */
        var minimumRankName by string(Rank.A.name)

        @get:Transient
        var minimumRank: Rank
            get() = Rank.entries.firstOrNull { it.name == minimumRankName } ?: Rank.A
            set(value) {
                minimumRankName = value.name
            }
    }

    fun shouldShow(block: Block): Boolean {
        val enabled = when (block) {
            is FunctionBlock -> state.showFunctions
            is ClassBlock -> state.showClasses
        }
        return enabled && block.rank >= state.minimumRank
    }

    companion object {
        fun getInstance(): GdCodeCheckSettings = service()
    }
}
