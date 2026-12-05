package com.aeroreserve.ui.components;

import com.aeroreserve.ui.Theme;

import javax.swing.JButton;
import javax.swing.border.EmptyBorder;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;

/**
 * Sidebar navigation button with a selected accent bar and hover feedback.
 */
public class NavButton extends JButton {

    private boolean selectedState;

    public NavButton(String text) {
        super(text);
        setFont(Theme.regular(13.5f));
        setForeground(new Color(0xD7E6F8));
        setHorizontalAlignment(LEFT);
        setBorder(new EmptyBorder(11, 18, 11, 18));
        setContentAreaFilled(false);
        setFocusPainted(false);
        setBorderPainted(false);
        setOpaque(false);
        setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        setRolloverEnabled(true);
    }

    public void setSelectedState(boolean selectedState) {
        this.selectedState = selectedState;
        setFont(selectedState ? Theme.bold(13.5f) : Theme.regular(13.5f));
        setForeground(selectedState ? Color.WHITE : new Color(0xC7DCF4));
        repaint();
    }

    public boolean isSelectedState() {
        return selectedState;
    }

    @Override
    protected void paintComponent(Graphics graphics) {
        Graphics2D g2 = (Graphics2D) graphics.create();
        try {
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            if (selectedState) {
                g2.setColor(new Color(255, 255, 255, 32));
                g2.fillRoundRect(10, 3, getWidth() - 20, getHeight() - 6, 12, 12);
                g2.setColor(Theme.ACCENT);
                g2.fillRoundRect(14, 11, 3, getHeight() - 22, 3, 3);
            } else if (getModel().isRollover()) {
                g2.setColor(new Color(255, 255, 255, 18));
                g2.fillRoundRect(10, 3, getWidth() - 20, getHeight() - 6, 12, 12);
            }
        } finally {
            g2.dispose();
        }
        super.paintComponent(graphics);
    }
}
