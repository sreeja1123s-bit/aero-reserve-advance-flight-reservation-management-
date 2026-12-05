package com.aeroreserve.ui.components;

import com.aeroreserve.ui.Theme;

import javax.swing.JComponent;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;

/**
 * Animated-looking green success tick used on the confirmation screen.
 */
public class SuccessIcon extends JComponent {

    public SuccessIcon() {
        setOpaque(false);
        setPreferredSize(new java.awt.Dimension(92, 92));
        setMinimumSize(new java.awt.Dimension(92, 92));
        setMaximumSize(new java.awt.Dimension(92, 92));
    }

    @Override
    protected void paintComponent(Graphics graphics) {
        Graphics2D g2 = (Graphics2D) graphics.create();
        try {
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            int size = Math.min(getWidth(), getHeight());
            int x = (getWidth() - size) / 2;
            int y = (getHeight() - size) / 2;

            g2.setColor(new Color(Theme.SUCCESS.getRed(), Theme.SUCCESS.getGreen(),
                    Theme.SUCCESS.getBlue(), 28));
            g2.fillOval(x, y, size, size);

            int inset = 10;
            g2.setColor(Theme.SUCCESS);
            g2.fillOval(x + inset, y + inset, size - inset * 2, size - inset * 2);

            g2.setColor(Color.WHITE);
            g2.setStroke(new BasicStroke(5f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            g2.drawLine(x + size / 3, y + size / 2, x + size / 2 - 2, y + size * 2 / 3);
            g2.drawLine(x + size / 2 - 2, y + size * 2 / 3, x + size * 2 / 3, y + size / 3);
        } finally {
            g2.dispose();
        }
    }
}
