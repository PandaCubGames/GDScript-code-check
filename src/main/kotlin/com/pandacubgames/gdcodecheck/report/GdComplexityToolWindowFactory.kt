package com.pandacubgames.gdcodecheck.report

import com.intellij.openapi.application.smartReadAction
import com.intellij.openapi.project.DumbAware
import com.intellij.openapi.project.Project
import com.intellij.openapi.wm.ToolWindow
import com.intellij.openapi.wm.ToolWindowFactory
import com.intellij.psi.search.FilenameIndex
import com.intellij.psi.search.GlobalSearchScope
import com.intellij.ui.content.ContentFactory

class GdComplexityToolWindowFactory : ToolWindowFactory, DumbAware {

    /** The tool window is only offered in projects that have GDScript files. */
    override suspend fun isApplicableAsync(project: Project): Boolean = smartReadAction(project) {
        FilenameIndex.getAllFilesByExt(project, "gd", GlobalSearchScope.projectScope(project)).isNotEmpty()
    }

    override fun createToolWindowContent(project: Project, toolWindow: ToolWindow) {
        val panel = GdComplexityPanel(project, toolWindow.disposable)
        toolWindow.contentManager.addContent(ContentFactory.getInstance().createContent(panel, "", false))
        panel.refresh()
    }
}
