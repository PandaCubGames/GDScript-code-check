package com.pandacubgames.gdcodecheck.codevision

import com.intellij.codeInsight.codeVision.CodeVisionAnchorKind
import com.intellij.codeInsight.codeVision.CodeVisionEntry
import com.intellij.codeInsight.codeVision.CodeVisionEntryExtraActionModel
import com.intellij.codeInsight.codeVision.CodeVisionHost
import com.intellij.codeInsight.codeVision.CodeVisionProvider
import com.intellij.codeInsight.codeVision.CodeVisionRelativeOrdering
import com.intellij.codeInsight.codeVision.CodeVisionState
import com.intellij.codeInsight.codeVision.ui.model.ClickableTextCodeVisionEntry
import com.intellij.openapi.components.service
import com.intellij.openapi.editor.Editor
import com.intellij.openapi.fileEditor.FileDocumentManager
import com.intellij.openapi.options.ShowSettingsUtil
import com.intellij.openapi.project.ProjectManager
import com.intellij.openapi.util.TextRange
import com.pandacubgames.gdcodecheck.analysis.Block
import com.pandacubgames.gdcodecheck.analysis.ClassBlock
import com.pandacubgames.gdcodecheck.analysis.FunctionBlock
import com.pandacubgames.gdcodecheck.complexityReport
import com.pandacubgames.gdcodecheck.isGdScript
import com.pandacubgames.gdcodecheck.settings.GdCodeCheckConfigurable
import com.pandacubgames.gdcodecheck.settings.GdCodeCheckSettings

/**
 * Shows the gdradon complexity score above every function and inner class of a GDScript file.
 *
 * The score comes from the text of the editor, not from PSI, so the hints do not depend on a
 * particular GDScript plugin and follow the file as it is typed.
 */
class GdComplexityCodeVisionProvider : CodeVisionProvider<Unit> {

    override val id: String get() = ID
    override val name: String get() = NAME
    override val defaultAnchor: CodeVisionAnchorKind get() = CodeVisionAnchorKind.Default
    override val relativeOrderings: List<CodeVisionRelativeOrdering> get() = emptyList()

    override fun precomputeOnUiThread(editor: Editor) {}

    override fun computeCodeVision(editor: Editor, uiData: Unit): CodeVisionState {
        val document = editor.document
        if (!FileDocumentManager.getInstance().getFile(document).isGdScript()) return CodeVisionState.READY_EMPTY

        val settings = GdCodeCheckSettings.getInstance()
        val entries = document.complexityReport().allBlocks
            .filter(settings::shouldShow)
            .map { block -> TextRange(block.nameOffset, block.nameEndOffset) to entryFor(block) }
        return CodeVisionState.Ready(entries)
    }

    // The overload that also receives the entry does not exist in every IDE the plugin supports,
    // and its default implementation calls this one.
    @Suppress("OVERRIDE_DEPRECATION")
    override fun handleExtraAction(editor: Editor, textRange: TextRange, actionId: String) {
        if (actionId == SETTINGS_ACTION) {
            ShowSettingsUtil.getInstance().showSettingsDialog(editor.project, GdCodeCheckConfigurable::class.java)
        }
    }

    private fun entryFor(block: Block): CodeVisionEntry {
        val text = "complexity ${block.rank} (${block.complexity})"
        return ClickableTextCodeVisionEntry(
            text = text,
            providerId = ID,
            onClick = { event, editor -> ComplexityBreakdownPopup.show(editor, event, block) },
            icon = RankIcon.of(block.rank),
            longPresentation = text,
            tooltip = tooltipFor(block),
            extraActions = listOf(CodeVisionEntryExtraActionModel("Complexity Hint Settings…", SETTINGS_ACTION)),
        )
    }

    private fun tooltipFor(block: Block): String {
        val subject = when (block) {
            is FunctionBlock -> "Cyclomatic complexity ${block.complexity}"
            is ClassBlock -> "Average method complexity ${block.complexity}"
        }
        return "$subject, rank ${block.rank}: ${block.rank.description}. Click for the breakdown."
    }

    companion object {
        const val ID = "gdscript.complexity"
        const val NAME = "GDScript complexity"
        private const val SETTINGS_ACTION = "gdscript.complexity.settings"

        /** Recomputes the hints of every open editor, after a change of settings. */
        fun refreshAllEditors() {
            for (project in ProjectManager.getInstance().openProjects) {
                if (project.isDisposed) continue
                project.service<CodeVisionHost>()
                    .invalidateProvider(CodeVisionHost.LensInvalidateSignal(null, listOf(ID)))
            }
        }
    }
}
