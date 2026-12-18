package com.pandacubgames.gdcodecheck.analysis

/**
 * One script of a project with its complexity report.
 *
 * @property path path of the script relative to the project, with `/` separators
 */
data class ScriptReport(val path: String, val report: FileReport) {

    /** The most complex function or inner class, or `null` for a script that declares none. */
    val worstBlock: Block? = report.allBlocks.maxByOrNull { it.complexity }

    /**
     * The letter of the script: that of its worst block. gdradon ranks functions and classes
     * only, so a script without any has no rank.
     */
    val rank: Rank? get() = worstBlock?.rank

    /** Whether the script sits in an `addons` folder, where Godot keeps third-party plugins. */
    val isAddon: Boolean get() = "addons" in path.split('/').dropLast(1)

    /** The blocks ranked [rank] or worse, most complex first. */
    fun blocksAtOrWorse(rank: Rank): List<Block> =
        report.allBlocks.filter { it.rank >= rank }.sortedWith(compareByDescending<Block> { it.complexity }.thenBy { it.offset })
}

/** The complexity of every script of a project. */
class ProjectReport(scripts: Collection<ScriptReport>) {

    val scripts: List<ScriptReport> = scripts.sortedBy { it.path }

    /** The same report with the scripts under `addons` folders left out. */
    fun withoutAddons(): ProjectReport = ProjectReport(scripts.filterNot { it.isAddon })

    /** The scripts ranked [rank] or worse, worst first. Scripts without a rank are never included. */
    fun atOrWorse(rank: Rank): List<ScriptReport> =
        scripts
            .filter { script -> script.rank?.let { it >= rank } == true }
            .sortedWith(compareByDescending<ScriptReport> { it.worstBlock!!.complexity }.thenBy { it.path })

    companion object {
        val EMPTY = ProjectReport(emptyList())
    }
}
