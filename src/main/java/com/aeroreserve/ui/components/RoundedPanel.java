package com.aeroreserve.ui.components;

import javax.swing.JPanel;
import java.awt.Color;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.LayoutManager;
import java.awt.RenderingHints;

/**
 * White (or tinted) card with rounded corners and a subtle drop shadow.
 */
public class RoundedPanel extends JPanel {

    private Color fillColor;
    private int arc = 18;
    private boolean shadow = true;

    public RoundedPanel() {
        this(null, Color.WHITE, 18, true);
    }

    public RoundedPanel(LayoutManager layout, Color fillColor, int arc) {
        this(layout, fillColor, arc, true);
    }

    public RoundedPanel(LayoutManager layout, Color fillColor, int arc, boolean shadow) {
        super(layout);
        this.fillColor = fillColor;
        this.arc = arc;
        this.shadow = shadow;
        setOpaque(false);
    }

    public void setFillColor(Color fillColor) {
        this.fillColor = fillColor;
        repaint();
    }

    public Color getFillColor() {
        return fillColor;
    }

    public void setShadow(boolean shadow) {
        this.shadow = shadow;
    }

    public void setArc(int arc) {
        this.arc = arc;
    }

    @Override
    protected void paintComponent(Graphics graphics) {
        Graphics2D g2 = (Graphics2D) graphics.create();
        try {
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            int width = getWidth();
            int height = getHeight();
            if (shadow) {
                g2.setColor(new Color(15, 23, 42, 16));
                g2.fillRoundRect(2, 3, width - 4, height - 5, arc, arc);
            }
            g2.setColor(fillColor == null ? Color.WHITE : fillColor);
            g2.fillRoundRect(0, 0, width - 3, height - 4, arc, arc);
        } finally {
            g2.dispose();
        }
        super.paintComponent(graphics);
    }
}
