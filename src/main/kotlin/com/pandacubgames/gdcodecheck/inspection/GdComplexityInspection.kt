package com.pandacubgames.gdcodecheck.inspection

import com.intellij.codeInspection.InspectionManager
import com.intellij.codeInspection.LocalInspectionTool
import com.intellij.codeInspection.ProblemDescriptor
import com.intellij.codeInspection.ProblemHighlightType
import com.intellij.codeInspection.options.OptPane
import com.intellij.codeInspection.options.OptPane.number
import com.intellij.codeInspection.options.OptPane.pane
import com.intellij.openapi.util.TextRange
import com.intellij.psi.PsiFile
import com.pandacubgames.gdcodecheck.analysis.GdComplexityAnalyzer
import com.pandacubgames.gdcodecheck.isGdScript

/**
 * Reports GDScript functions whose gdradon complexity is above a limit.
 *
 * It is registered for every language and picks GDScript files by extension, for the same
 * reason the hints do: it must not depend on which GDScript plugin is installed.
 */
class GdComplexityInspection : LocalInspectionTool() {

    @JvmField
    var maxComplexity: Int = DEFAULT_MAX_COMPLEXITY

    override fun getOptionsPane(): OptPane =
        pane(number("maxComplexity", "Highest complexity allowed:", 1, 1000))

    override fun checkFile(file: PsiFile, manager: InspectionManager, isOnTheFly: Boolean): Array<ProblemDescriptor>? {
        val viewProvider = file.viewProvider
        if (!viewProvider.virtualFile.isGdScript()) return null
        // A file with several PSI trees is still one script: report it once.
        if (viewProvider.getPsi(viewProvider.baseLanguage) !== file) return null

        val problems = GdComplexityAnalyzer.analyze(viewProvider.contents).allFunctions
            .filter { it.complexity > maxComplexity }
            .map { function ->
                manager.createProblemDescriptor(
                    file,
                    TextRange(function.nameOffset, function.nameEndOffset),
                    "Function '${function.name}' has cyclomatic complexity ${function.complexity} " +
                        "(rank ${function.rank}), above the limit of $maxComplexity",
                    ProblemHighlightType.GENERIC_ERROR_OR_WARNING,
                    isOnTheFly,
                )
            }
        return problems.toTypedArray().ifEmpty { null }
    }

    companion object {
        /** The top of rank B: the last score radon still calls "well structured and stable". */
        const val DEFAULT_MAX_COMPLEXITY = 10
    }
}
