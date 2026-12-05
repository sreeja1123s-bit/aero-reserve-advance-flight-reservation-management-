package com.aeroreserve.ui.components;

import com.aeroreserve.ui.Theme;
import com.aeroreserve.ui.Ui;

import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JPanel;
import java.awt.Component;
import java.awt.Dimension;

/**
 * Friendly empty state with an optional call-to-action.
 */
public class EmptyStatePanel extends JPanel {

    public EmptyStatePanel(String glyph, String title, String message, JButton action) {
        setOpaque(false);
        setLayout(new BoxLayout(this, BoxLayout.Y_AXIS));
        GlyphBadge badge = new GlyphBadge(glyph, Theme.SOFT_BLUE, Theme.PRIMARY, 64, true);
        badge.setAlignmentX(Component.CENTER_ALIGNMENT);
        add(Box.createVerticalGlue());
        add(badge);
        add(Box.createRigidArea(new Dimension(0, 16)));

        var titleLabel = Ui.label(title, Theme.bold(18), Theme.TEXT);
        titleLabel.setAlignmentX(Component.CENTER_ALIGNMENT);
        add(titleLabel);
        add(Box.createRigidArea(new Dimension(0, 8)));

        var messageLabel = Ui.label("<html><div style='text-align:center;width:380px'>"
                + Ui.escape(message) + "</div></html>", Theme.regular(12.5f), Theme.MUTED);
        messageLabel.setAlignmentX(Component.CENTER_ALIGNMENT);
        add(messageLabel);

        if (action != null) {
            add(Box.createRigidArea(new Dimension(0, 18)));
            action.setAlignmentX(Component.CENTER_ALIGNMENT);
            add(action);
        }
        add(Box.createVerticalGlue());
    }
}
