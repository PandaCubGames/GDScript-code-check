package com.pandacubgames.gdcodecheck.codevision

import com.intellij.codeInsight.codeVision.settings.CodeVisionGroupSettingProvider

/** Lists the hint under Settings | Editor | Inlay Hints | Code vision. */
class GdComplexityCodeVisionSettingProvider : CodeVisionGroupSettingProvider {

    override val groupId: String get() = GdComplexityCodeVisionProvider.ID

    override val groupName: String get() = GdComplexityCodeVisionProvider.NAME

    override val description: String
        get() = "Shows the cyclomatic complexity and rank of GDScript functions and inner classes, " +
            "as reported by gdradon from GDScript Toolkit."
}
