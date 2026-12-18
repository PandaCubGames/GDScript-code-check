package com.pandacubgames.gdcodecheck.report

import com.intellij.openapi.fileEditor.FileDocumentManager
import com.intellij.openapi.fileEditor.impl.LoadTextUtil
import com.intellij.openapi.progress.ProgressManager
import com.intellij.openapi.project.Project
import com.intellij.openapi.project.guessProjectDir
import com.intellij.openapi.roots.ProjectFileIndex
import com.intellij.openapi.vfs.VfsUtilCore
import com.intellij.openapi.vfs.VirtualFile
import com.intellij.psi.search.FilenameIndex
import com.intellij.psi.search.GlobalSearchScope
import com.pandacubgames.gdcodecheck.analysis.FileReport
import com.pandacubgames.gdcodecheck.analysis.GdComplexityAnalyzer
import com.pandacubgames.gdcodecheck.analysis.ProjectReport
import com.pandacubgames.gdcodecheck.analysis.ScriptReport
import com.pandacubgames.gdcodecheck.complexityReport

/** Scores every GDScript file of a project. */
object GdComplexityScanner {

    class Result(val report: ProjectReport, private val files: Map<String, VirtualFile>) {
        fun fileOf(script: ScriptReport): VirtualFile? = files[script.path]

        companion object {
            val EMPTY = Result(ProjectReport.EMPTY, emptyMap())
        }
    }

    /**
     * Has to be called in a read action, with indexes available. It checks for cancellation
     * between files, so it can run in a non-blocking read action.
     */
    fun scan(project: Project): Result {
        val files = HashMap<String, VirtualFile>()
        val scripts = ArrayList<ScriptReport>()
        for (file in FilenameIndex.getAllFilesByExt(project, "gd", GlobalSearchScope.projectScope(project))) {
            ProgressManager.checkCanceled()
            if (!file.isValid || file.isDirectory) continue
            val path = pathInProject(project, file)
            if (files.put(path, file) == null) scripts += ScriptReport(path, reportOf(file))
        }
        return Result(ProjectReport(scripts), files)
    }

    /** The path of [file] below its content root, or below the project folder, whichever applies. */
    private fun pathInProject(project: Project, file: VirtualFile): String {
        val base = ProjectFileIndex.getInstance(project).getContentRootForFile(file) ?: project.guessProjectDir()
        return base?.let { VfsUtilCore.getRelativePath(file, it) } ?: file.presentableUrl
    }

    /** A file open in an editor is scored as it is there, unsaved changes included. */
    private fun reportOf(file: VirtualFile): FileReport {
        FileDocumentManager.getInstance().getCachedDocument(file)?.let { return it.complexityReport() }
        return GdComplexityAnalyzer.analyze(LoadTextUtil.loadText(file))
    }
}
