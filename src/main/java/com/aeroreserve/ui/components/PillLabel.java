package com.aeroreserve.ui.components;

import com.aeroreserve.ui.Theme;

import javax.swing.JLabel;
import javax.swing.border.EmptyBorder;
import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;

/**
 * Small rounded status/tag label.
 */
public class PillLabel extends JLabel {

    private Color fillColor;
    private int arc = 999;

    public PillLabel(String text, Color foreground, Color fillColor) {
        super(text);
        this.fillColor = fillColor;
        setForeground(foreground);
        setFont(Theme.bold(11));
        setBorder(new EmptyBorder(4, 10, 4, 10));
        setOpaque(false);
    }

    public PillLabel(String text, Color foreground, Color fillColor, Font font) {
        this(text, foreground, fillColor);
        setFont(font);
    }

    public void setFillColor(Color fillColor) {
        this.fillColor = fillColor;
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
