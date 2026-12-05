package com.aeroreserve.ui.components;

import com.aeroreserve.ui.Theme;

import javax.swing.JPanel;
import java.awt.Color;
import java.awt.GradientPaint;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.LayoutManager;
import java.awt.RenderingHints;

/**
 * Rounded panel with a vertical/diagonal gradient, used for hero banners and highlights.
 */
public class GradientPanel extends JPanel {

    private Color start;
    private Color end;
    private int arc;
    private boolean shadow;

    public GradientPanel(LayoutManager layout, Color start, Color end, int arc, boolean shadow) {
        super(layout);
        this.start = start;
        this.end = end;
        this.arc = arc;
        this.shadow = shadow;
        setOpaque(false);
    }

    public static GradientPanel hero(LayoutManager layout) {
        return new GradientPanel(layout, Theme.PRIMARY_DARK, Theme.BLUE, 22, true);
    }

    @Override
    protected void paintComponent(Graphics graphics) {
        Graphics2D g2 = (Graphics2D) graphics.create();
        try {
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            int width = getWidth();
            int height = getHeight();
            if (shadow) {
                g2.setColor(new Color(8, 47, 99, 25));
                g2.fillRoundRect(2, 3, width - 4, height - 5, arc, arc);
            }
            g2.setPaint(new GradientPaint(0, 0, start, width, height, end));
            g2.fillRoundRect(0, 0, width - 3, height - 4, arc, arc);
        } finally {
            g2.dispose();
        }
        super.paintComponent(graphics);
    }
}
