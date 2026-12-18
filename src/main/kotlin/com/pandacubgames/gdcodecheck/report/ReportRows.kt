package com.pandacubgames.gdcodecheck.report

import com.pandacubgames.gdcodecheck.analysis.Block
import com.pandacubgames.gdcodecheck.analysis.ClassBlock
import com.pandacubgames.gdcodecheck.analysis.FunctionBlock
import com.pandacubgames.gdcodecheck.analysis.ProjectReport
import com.pandacubgames.gdcodecheck.analysis.Rank
import com.pandacubgames.gdcodecheck.analysis.ScriptReport

/** A function or class listed under its script. */
class BlockRow(val script: ScriptReport, val block: Block) {
    val label: String
        get() = when (block) {
            is FunctionBlock -> "func ${block.className?.let { "$it." }.orEmpty()}${block.name}"
            is ClassBlock -> "class ${block.name}"
        }
    val detail: String get() = "${block.rank} (${block.complexity}) \u00b7 line ${block.line}"
}

/** A script listed in the panel, with the blocks that put it there. */
class ScriptRow(val script: ScriptReport, val blocks: List<BlockRow>) {
    /** The block the script is ranked by, and where opening the row leads. */
    val worst: Block get() = script.worstBlock!!
    val label: String get() = script.path
    val detail: String get() = "${worst.rank} (${worst.complexity})"
}

/** What the complexity panel shows for a report, a chosen letter and the addons toggle. */
class ReportView(report: ProjectReport, val rank: Rank, showAddons: Boolean) {

    private val shown: ProjectReport = if (showAddons) report else report.withoutAddons()

    /** Scripts ranked [rank] or worse, worst first, each with its blocks at that rank or worse. */
    val rows: List<ScriptRow> = shown.atOrWorse(rank).map { script ->
        ScriptRow(script, script.blocksAtOrWorse(rank).map { BlockRow(script, it) })
    }

    val summary: String
        get() {
            val total = shown.scripts.size
            if (total == 0) return "No GDScript files"
            return "$total ${if (total == 1) "script" else "scripts"} scanned \u00b7 ${rows.size} at ${describe(rank)}"
        }

    /** Shown in place of the list when it is empty. */
    val emptyText: String
        get() = if (shown.scripts.isEmpty()) "No GDScript files in this project" else "No script at ${describe(rank)}"

    companion object {
        /** `C or worse`; just `F` for the last rank, which has nothing worse. */
        fun describe(rank: Rank): String = if (rank == Rank.entries.last()) rank.name else "${rank.name} or worse"
    }
}
