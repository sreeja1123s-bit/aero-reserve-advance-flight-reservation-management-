package com.aeroreserve.ui.components;

import com.aeroreserve.ui.Theme;

import javax.swing.JComponent;
import java.awt.Color;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;

/**
 * Horizontal progress tracker for the five-step booking wizard.
 */
public class StepIndicator extends JComponent {

    private final String[] steps;
    private int currentIndex;

    public StepIndicator(String... steps) {
        this.steps = steps;
        setOpaque(false);
        setPreferredSize(new java.awt.Dimension(0, 76));
        setMinimumSize(new java.awt.Dimension(300, 76));
    }

    public void setCurrentStep(int currentIndex) {
        this.currentIndex = Math.max(0, Math.min(currentIndex, steps.length));
        repaint();
    }

    public int getCurrentStep() {
        return currentIndex;
    }

    @Override
    protected void paintComponent(Graphics graphics) {
        super.paintComponent(graphics);
        if (getWidth() <= 0) return;
        Graphics2D g2 = (Graphics2D) graphics.create();
        try {
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING,
                    RenderingHints.VALUE_TEXT_ANTIALIAS_ON);

            int count = steps.length;
            int side = 34;
            float gap = count == 1 ? 0 : (getWidth() - side * 2f) / (count - 1f);
            int lineY = 23;
            int radius = 13;

            g2.setStroke(new java.awt.BasicStroke(2f));
            g2.setColor(new Color(0xE2E8F0));
            g2.drawLine(side, lineY, getWidth() - side, lineY);

            float completedX = side + gap * Math.min(currentIndex, count - 1);
            if (currentIndex > 0) {
                g2.setColor(Theme.SUCCESS);
                g2.drawLine(side, lineY, Math.round(completedX), lineY);
            }

            for (int i = 0; i < count; i++) {
                int centerX = Math.round(side + gap * i);
                boolean completed = i < currentIndex;
                boolean active = i == currentIndex;

                if (active) {
                    g2.setColor(new Color(Theme.ACCENT.getRed(), Theme.ACCENT.getGreen(),
                            Theme.ACCENT.getBlue(), 36));
                    g2.fillOval(centerX - radius - 5, lineY - radius - 5,
                            (radius + 5) * 2, (radius + 5) * 2);
                }

                g2.setColor(completed ? Theme.SUCCESS : active ? Theme.PRIMARY : Color.WHITE);
                g2.fillOval(centerX - radius, lineY - radius, radius * 2, radius * 2);
                g2.setColor(completed || active ? g2.getColor() : new Color(0xCBD5E1));
                g2.setStroke(new java.awt.BasicStroke(1.5f));
                g2.drawOval(centerX - radius, lineY - radius, radius * 2, radius * 2);

                String number = completed ? "\u2713" : String.valueOf(i + 1);
                Font font = Theme.bold(completed ? 12 : 11);
                g2.setFont(font);
                g2.setColor(completed || active ? Color.WHITE : Theme.SUBTLE);
                FontMetrics metrics = g2.getFontMetrics();
                int textX = centerX - metrics.stringWidth(number) / 2;
                int textY = lineY - (metrics.getAscent() + metrics.getDescent()) / 2 + metrics.getAscent();
                g2.drawString(number, textX, textY);

                Font labelFont = i == currentIndex ? Theme.bold(10.5f) : Theme.regular(10.5f);
                g2.setFont(labelFont);
                g2.setColor(i == currentIndex ? Theme.PRIMARY
                        : completed ? Theme.SUCCESS : Theme.SUBTLE);
                FontMetrics labelMetrics = g2.getFontMetrics();
                int labelWidth = labelMetrics.stringWidth(steps[i]);
                g2.drawString(steps[i], centerX - labelWidth / 2, 54);
            }
        } finally {
            g2.dispose();
        }
    }
}
