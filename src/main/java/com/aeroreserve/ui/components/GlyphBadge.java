package com.aeroreserve.ui.components;

import com.aeroreserve.ui.Theme;

import javax.swing.JLabel;
import javax.swing.SwingConstants;
import java.awt.Color;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;

/**
 * Circular or rounded-square badge showing initials or an icon glyph.
 */
public class GlyphBadge extends JLabel {

    private Color fillColor;
    private Color textColor;
    private boolean circle = true;
    private int arc = 14;

    public GlyphBadge(String text, Color fillColor, Color textColor, int size, boolean circle) {
        super(text, SwingConstants.CENTER);
        this.fillColor = fillColor;
        this.textColor = textColor;
        this.circle = circle;
        this.arc = circle ? size : 14;
        setForeground(textColor);
        setFont(Theme.bold(size * 0.36f));
        setPreferredSize(new java.awt.Dimension(size, size));
        setMinimumSize(new java.awt.Dimension(size, size));
        setMaximumSize(new java.awt.Dimension(size, size));
        setOpaque(false);
    }

    public void setFillColor(Color fillColor) {
        this.fillColor = fillColor;
        repaint();
    }

    public void setTextColor(Color textColor) {
        this.textColor = textColor;
        setForeground(textColor);
        repaint();
    }

    @Override
    protected void paintComponent(Graphics graphics) {
        Graphics2D g2 = (Graphics2D) graphics.create();
        try {
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g2.setColor(fillColor);
            g2.fillRoundRect(0, 0, getWidth(), getHeight(), arc, arc);
        } finally {
            g2.dispose();
        }
        super.paintComponent(graphics);
    }
}
