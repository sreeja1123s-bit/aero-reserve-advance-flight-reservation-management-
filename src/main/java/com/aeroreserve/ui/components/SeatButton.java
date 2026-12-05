package com.aeroreserve.ui.components;

import com.aeroreserve.model.Seat;
import com.aeroreserve.ui.Theme;
import com.aeroreserve.utils.Formats;

import javax.swing.JToggleButton;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;

/**
 * Seat map tile with clear available / selected / occupied / cabin styling.
 */
public class SeatButton extends JToggleButton {

    private final Seat seat;

    public SeatButton(Seat seat) {
        this.seat = seat;
        setText(seat.getSeatNumber());
        setFont(Theme.bold(9.5f));
        setFocusable(false);
        setContentAreaFilled(false);
        setBorderPainted(false);
        setOpaque(false);
        setPreferredSize(new Dimension(40, 34));
        setMinimumSize(new Dimension(36, 32));
        setCursor(seat.isAvailable()
                ? Cursor.getPredefinedCursor(Cursor.HAND_CURSOR)
                : Cursor.getDefaultCursor());
        setEnabled(seat.isAvailable());
        setToolTipText(seat.getSeatNumber() + "  \u00B7  " + seat.getCabinLabel()
                + "  \u00B7  " + Formats.money(seat.getPrice())
                + (seat.isAvailable() ? "" : "  \u00B7  Occupied"));
        addItemListener(event -> repaint());
    }

    public Seat getSeat() {
        return seat;
    }

    @Override
    protected void paintComponent(Graphics graphics) {
        Graphics2D g2 = (Graphics2D) graphics.create();
        try {
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING,
                    RenderingHints.VALUE_TEXT_ANTIALIAS_ON);

            boolean occupied = !seat.isAvailable();
            boolean selected = isSelected();
            boolean business = seat.isBusiness();
            boolean hover = getModel().isRollover() && !occupied;

            Color fill;
            Color border;
            Color foreground;
            if (occupied) {
                fill = new Color(0xE9EEF5);
                border = new Color(0xE2E8F0);
                foreground = new Color(0xA8B5C5);
            } else if (selected) {
                fill = Theme.PRIMARY;
                border = Theme.PRIMARY;
                foreground = Color.WHITE;
            } else if (business) {
                fill = hover ? new Color(0xFBE9BE) : Theme.GOLD_BG;
                border = new Color(0xE7C878);
                foreground = Theme.GOLD;
            } else {
                fill = hover ? new Color(0xEAF4FF) : Color.WHITE;
                border = hover ? Theme.ACCENT : new Color(0xC9D8EA);
                foreground = new Color(0x334155);
            }

            g2.setColor(fill);
            g2.fillRoundRect(0, 0, getWidth() - 1, getHeight() - 1, 9, 9);
            g2.setColor(border);
            g2.drawRoundRect(0, 0, getWidth() - 2, getHeight() - 2, 9, 9);

            if (selected) {
                g2.setColor(new Color(255, 255, 255, 70));
                g2.drawRoundRect(2, 2, getWidth() - 5, getHeight() - 5, 7, 7);
            }

            setForeground(foreground);
            setFont(Theme.bold(business ? 9.5f : 9f));
        } finally {
            g2.dispose();
        }
        super.paintComponent(graphics);
    }
}
