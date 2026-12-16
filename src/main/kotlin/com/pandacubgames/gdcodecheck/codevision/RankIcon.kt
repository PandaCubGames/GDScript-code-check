package com.pandacubgames.gdcodecheck.codevision

import com.intellij.ui.JBColor
import com.intellij.util.ui.JBUI
import com.pandacubgames.gdcodecheck.analysis.Rank
import java.awt.Color
import java.awt.Component
import java.awt.Graphics
import java.awt.Graphics2D
import java.awt.RenderingHints
import javax.swing.Icon

/** A dot in the colour gdradon prints the rank in: green for A and B, yellow for C and D, red for E and F. */
class RankIcon private constructor(private val color: Color) : Icon {

    override fun paintIcon(c: Component?, g: Graphics, x: Int, y: Int) {
        val g2 = g.create() as Graphics2D
        try {
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON)
            g2.color = color
            val inset = JBUI.scale(INSET)
            val diameter = iconWidth - 2 * inset
            g2.fillOval(x + inset, y + inset, diameter, diameter)
        } finally {
            g2.dispose()
        }
    }

    override fun getIconWidth(): Int = JBUI.scale(SIZE)

    override fun getIconHeight(): Int = JBUI.scale(SIZE)

    companion object {
        private const val SIZE = 12
        private const val INSET = 2

        private val LOW = RankIcon(JBColor(Color(0x59A869), Color(0x499C54)))
        private val MODERATE = RankIcon(JBColor(Color(0xEDA200), Color(0xF0A732)))
        private val HIGH = RankIcon(JBColor(Color(0xDB5860), Color(0xC75450)))

        fun of(rank: Rank): Icon = when (rank) {
            Rank.A, Rank.B -> LOW
            Rank.C, Rank.D -> MODERATE
            Rank.E, Rank.F -> HIGH
        }
    }
}
