package com.pandacubgames.gdcodecheck

import com.intellij.openapi.editor.Document
import com.intellij.openapi.util.Key
import com.intellij.openapi.vfs.VirtualFile
import com.pandacubgames.gdcodecheck.analysis.FileReport
import com.pandacubgames.gdcodecheck.analysis.GdComplexityAnalyzer

/**
 * GDScript files are recognised by extension, so the plugin works whichever GDScript plugin
 * provides the language, and without one.
 */
fun VirtualFile?.isGdScript(): Boolean = this != null && "gd".equals(extension, ignoreCase = true)

private class CachedReport(val stamp: Long, val report: FileReport)

private val REPORT_KEY = Key.create<CachedReport>("gdcodecheck.report")

/** The complexity report of the current text of the document, computed once per modification. */
fun Document.complexityReport(): FileReport {
    val stamp = modificationStamp
    getUserData(REPORT_KEY)?.let { if (it.stamp == stamp) return it.report }
    val report = GdComplexityAnalyzer.analyze(immutableCharSequence)
    putUserData(REPORT_KEY, CachedReport(stamp, report))
    return report
}
