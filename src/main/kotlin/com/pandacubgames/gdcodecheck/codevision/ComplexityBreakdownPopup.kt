package com.pandacubgames.gdcodecheck.codevision

import com.intellij.openapi.editor.Editor
import com.intellij.openapi.editor.ScrollType
import com.intellij.openapi.ui.popup.JBPopupFactory
import com.intellij.openapi.wm.IdeFocusManager
import com.intellij.ui.ColoredListCellRenderer
import com.intellij.ui.SimpleTextAttributes
import com.intellij.ui.awt.RelativePoint
import com.pandacubgames.gdcodecheck.analysis.Block
import com.pandacubgames.gdcodecheck.analysis.ClassBlock
import com.pandacubgames.gdcodecheck.analysis.FunctionBlock
import java.awt.event.MouseEvent
import javax.swing.Icon
import javax.swing.JList

/**
 * The popup behind a complexity hint: what the score is made of, one row per contribution.
 * Choosing a row moves the caret there.
 */
object ComplexityBreakdownPopup {

    /** @property offset where choosing the row moves the caret */
    internal class Row(val label: String, val detail: String, val offset: Int, val icon: Icon? = null)

    fun show(editor: Editor, event: MouseEvent?, block: Block) {
        val popup = JBPopupFactory.getInstance()
            .createPopupChooserBuilder(rowsFor(block))
            .setTitle(titleFor(block))
            .setRenderer(RowRenderer())
            .setNamerForFiltering { it.label }
            .setItemChosenCallback { row -> navigate(editor, row.offset) }
            .createPopup()
        if (event != null) popup.show(RelativePoint(event)) else popup.showInBestPositionFor(editor)
    }

    internal fun titleFor(block: Block): String = when (block) {
        is FunctionBlock -> "${block.name}: complexity ${block.rank} (${block.complexity})"
        is ClassBlock -> when (block.methods.size) {
            0 -> "${block.name}: complexity ${block.rank} (${block.complexity}), no methods"
            1 -> "${block.name}: complexity ${block.rank} (${block.complexity}), from its method"
            else -> "${block.name}: complexity ${block.rank} (${block.complexity}), " +
                "average of ${block.methods.size} methods plus 1"
        }
    }

    internal fun rowsFor(block: Block): List<Row> = when (block) {
        is FunctionBlock -> rowsFor(block)
        is ClassBlock -> rowsFor(block)
    }

    /** One row per point of the score: the function itself, then each branch. */
    private fun rowsFor(function: FunctionBlock): List<Row> =
        listOf(Row("func ${function.name}", "line ${function.line}", function.nameOffset)) +
            function.decisionPoints.map { Row(it.kind.keyword, "line ${it.line}", it.offset) }

    private fun rowsFor(cls: ClassBlock): List<Row> =
        if (cls.methods.isEmpty()) listOf(Row("class ${cls.name}", "line ${cls.line}", cls.nameOffset))
        else cls.methods.map {
            Row("func ${it.name}", "${it.rank} (${it.complexity})", it.nameOffset, RankIcon.of(it.rank))
        }

    private fun navigate(editor: Editor, offset: Int) {
        if (editor.isDisposed) return
        editor.caretModel.moveToOffset(offset.coerceIn(0, editor.document.textLength))
        editor.selectionModel.removeSelection()
        editor.scrollingModel.scrollToCaret(ScrollType.CENTER)
        IdeFocusManager.getGlobalInstance().requestFocus(editor.contentComponent, true)
    }

    private class RowRenderer : ColoredListCellRenderer<Row>() {
        override fun customizeCellRenderer(list: JList<out Row>, value: Row, index: Int, selected: Boolean, hasFocus: Boolean) {
            icon = value.icon
            append(value.label)
            append("  ${value.detail}", SimpleTextAttributes.GRAYED_ATTRIBUTES)
        }
    }
}
