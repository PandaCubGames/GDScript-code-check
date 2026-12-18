package com.pandacubgames.gdcodecheck.report

import com.intellij.icons.AllIcons
import com.intellij.ide.util.PropertiesComponent
import com.intellij.openapi.Disposable
import com.intellij.openapi.actionSystem.ActionManager
import com.intellij.openapi.actionSystem.ActionUpdateThread
import com.intellij.openapi.actionSystem.AnActionEvent
import com.intellij.openapi.actionSystem.DefaultActionGroup
import com.intellij.openapi.application.ModalityState
import com.intellij.openapi.application.ReadAction
import com.intellij.openapi.fileEditor.OpenFileDescriptor
import com.intellij.openapi.project.DumbAwareAction
import com.intellij.openapi.project.Project
import com.intellij.openapi.ui.ComboBox
import com.intellij.openapi.ui.SimpleToolWindowPanel
import com.intellij.ui.ColoredListCellRenderer
import com.intellij.ui.ColoredTreeCellRenderer
import com.intellij.ui.DoubleClickListener
import com.intellij.ui.ScrollPaneFactory
import com.intellij.ui.SimpleTextAttributes
import com.intellij.ui.TreeUIHelper
import com.intellij.ui.components.JBCheckBox
import com.intellij.ui.components.JBLabel
import com.intellij.ui.treeStructure.Tree
import com.intellij.util.concurrency.AppExecutorUtil
import com.intellij.util.ui.JBUI
import com.intellij.util.ui.tree.TreeUtil
import com.pandacubgames.gdcodecheck.analysis.Block
import com.pandacubgames.gdcodecheck.analysis.Rank
import com.pandacubgames.gdcodecheck.analysis.ScriptReport
import com.pandacubgames.gdcodecheck.codevision.RankIcon
import org.jetbrains.concurrency.CancellablePromise
import java.awt.FlowLayout
import java.awt.event.KeyAdapter
import java.awt.event.KeyEvent
import java.awt.event.MouseEvent
import java.util.concurrent.Callable
import javax.swing.JList
import javax.swing.JPanel
import javax.swing.JTree
import javax.swing.tree.DefaultMutableTreeNode
import javax.swing.tree.DefaultTreeModel

/**
 * The content of the "GDScript Complexity" tool window: the scripts of the project ranked at a
 * chosen letter or worse, each with the functions and classes that put it there.
 */
class GdComplexityPanel(private val project: Project, private val parent: Disposable) :
    SimpleToolWindowPanel(true, true) {

    private val properties = PropertiesComponent.getInstance(project)
    private val rankChooser = ComboBox(Rank.entries.toTypedArray())
    private val addonsToggle = JBCheckBox("Show addons")
    private val summary = JBLabel()
    private val root = DefaultMutableTreeNode()
    private val treeModel = DefaultTreeModel(root)
    private val tree = Tree(treeModel)

    private var result = GdComplexityScanner.Result.EMPTY
    private var scanned = false

    /** What the list currently shows. */
    internal var view = ReportView(result.report, Rank.A, true)
        private set

    init {
        rankChooser.selectedItem = Rank.entries.firstOrNull { it.name == properties.getValue(RANK_KEY) } ?: Rank.A
        rankChooser.renderer = RankRenderer()
        addonsToggle.isSelected = properties.getBoolean(ADDONS_KEY, true)
        addonsToggle.toolTipText = "Include the scripts in addons folders"
        rankChooser.addActionListener { filterChanged() }
        addonsToggle.addActionListener { filterChanged() }

        tree.isRootVisible = false
        tree.showsRootHandles = true
        tree.cellRenderer = RowRenderer()
        TreeUIHelper.getInstance().installTreeSpeedSearch(tree)
        object : DoubleClickListener() {
            override fun onDoubleClick(event: MouseEvent): Boolean = openSelectedRow()
        }.installOn(tree)
        tree.addKeyListener(object : KeyAdapter() {
            override fun keyPressed(event: KeyEvent) {
                if (event.keyCode == KeyEvent.VK_ENTER && openSelectedRow()) event.consume()
            }
        })

        toolbar = createToolbar()
        setContent(ScrollPaneFactory.createScrollPane(tree, true))
        showView()
    }

    /** Scans the project in the background and shows the result when it is ready. */
    fun refresh(): CancellablePromise<GdComplexityScanner.Result> {
        summary.text = "Scanning\u2026"
        return ReadAction.nonBlocking(Callable { GdComplexityScanner.scan(project) })
            .inSmartMode(project)
            .expireWith(parent)
            .coalesceBy(this)
            .finishOnUiThread(ModalityState.any()) { scan ->
                result = scan
                scanned = true
                showView()
            }
            .submit(AppExecutorUtil.getAppExecutorService())
    }

    internal fun selectRank(rank: Rank) {
        rankChooser.selectedItem = rank
    }

    internal fun showAddons(show: Boolean) {
        addonsToggle.isSelected = show
        filterChanged()
    }

    private fun createToolbar(): JPanel {
        val refresh = object : DumbAwareAction("Refresh", "Scan the project's GDScript files again", AllIcons.Actions.Refresh) {
            override fun actionPerformed(event: AnActionEvent) {
                refresh()
            }

            override fun getActionUpdateThread(): ActionUpdateThread = ActionUpdateThread.BGT
        }
        val actions = ActionManager.getInstance().createActionToolbar("GdScriptComplexityReport", DefaultActionGroup(refresh), true)
        actions.targetComponent = this

        val bar = JPanel(FlowLayout(FlowLayout.LEFT, JBUI.scale(8), JBUI.scale(2)))
        bar.add(actions.component)
        bar.add(JBLabel("Show rank:"))
        bar.add(rankChooser)
        bar.add(addonsToggle)
        bar.add(summary)
        return bar
    }

    private fun filterChanged() {
        properties.setValue(RANK_KEY, selectedRank().name, Rank.A.name)
        properties.setValue(ADDONS_KEY, addonsToggle.isSelected, true)
        showView()
    }

    private fun selectedRank(): Rank = rankChooser.selectedItem as? Rank ?: Rank.A

    private fun showView() {
        view = ReportView(result.report, selectedRank(), addonsToggle.isSelected)
        root.removeAllChildren()
        for (row in view.rows) {
            val node = DefaultMutableTreeNode(row)
            row.blocks.forEach { node.add(DefaultMutableTreeNode(it)) }
            root.add(node)
        }
        treeModel.reload()
        // A short list is shown open; a long one stays folded so the scripts can be scanned.
        if (view.rows.sumOf { it.blocks.size + 1 } <= EXPAND_LIMIT) TreeUtil.expandAll(tree)

        if (scanned) {
            summary.text = view.summary
            tree.emptyText.text = view.emptyText
        } else {
            tree.emptyText.text = "Scanning\u2026"
        }
    }

    private fun openSelectedRow(): Boolean {
        val node = tree.selectionPath?.lastPathComponent as? DefaultMutableTreeNode ?: return false
        return when (val row = node.userObject) {
            is ScriptRow -> open(row.script, row.worst)
            is BlockRow -> open(row.script, row.block)
            else -> false
        }
    }

    /** Opens [script] in an editor with the caret on the name of [block]. */
    internal fun open(script: ScriptReport, block: Block): Boolean {
        val file = result.fileOf(script)?.takeIf { it.isValid } ?: return false
        OpenFileDescriptor(project, file, block.nameOffset).navigate(true)
        return true
    }

    /** The number of script rows in the list, as drawn. */
    internal val shownScriptCount: Int get() = root.childCount

    private class RowRenderer : ColoredTreeCellRenderer() {
        override fun customizeCellRenderer(
            tree: JTree, value: Any?, selected: Boolean, expanded: Boolean, leaf: Boolean, row: Int, hasFocus: Boolean,
        ) {
            when (val item = (value as? DefaultMutableTreeNode)?.userObject) {
                is ScriptRow -> {
                    icon = RankIcon.of(item.worst.rank)
                    append(item.label)
                    append("  ${item.detail}", SimpleTextAttributes.GRAYED_ATTRIBUTES)
                }
                is BlockRow -> {
                    icon = RankIcon.of(item.block.rank)
                    append(item.label)
                    append("  ${item.detail}", SimpleTextAttributes.GRAYED_ATTRIBUTES)
                }
            }
        }
    }

    private class RankRenderer : ColoredListCellRenderer<Rank>() {
        override fun customizeCellRenderer(list: JList<out Rank>, value: Rank?, index: Int, selected: Boolean, hasFocus: Boolean) {
            if (value != null) append(ReportView.describe(value))
        }
    }

    private companion object {
        const val RANK_KEY = "gdcodecheck.report.rank"
        const val ADDONS_KEY = "gdcodecheck.report.showAddons"
        const val EXPAND_LIMIT = 60
    }
}
