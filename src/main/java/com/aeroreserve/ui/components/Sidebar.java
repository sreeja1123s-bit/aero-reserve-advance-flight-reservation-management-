package com.aeroreserve.ui.components;

import com.aeroreserve.model.User;
import com.aeroreserve.ui.Theme;
import com.aeroreserve.ui.Ui;

import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.border.EmptyBorder;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.Font;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

/**
 * Dark-blue navigation rail shared by passenger and administrator shells.
 */
public class Sidebar extends JPanel {

    private final Map<String, NavButton> buttons = new HashMap<>();
    private final Consumer<String> onNavigate;

    public Sidebar(User user, boolean admin, List<NavItem> items,
                   Consumer<String> onNavigate, Runnable onLogout) {
        this.onNavigate = onNavigate;
        setLayout(new BoxLayout(this, BoxLayout.Y_AXIS));
        setBackground(Theme.SIDEBAR);
        setPreferredSize(new Dimension(252, 0));
        setBorder(new EmptyBorder(24, 12, 20, 12));

        add(buildBrand(admin));
        add(Box.createRigidArea(new Dimension(0, 22)));

        for (NavItem item : items) {
            NavButton button = new NavButton(item.glyph() + "   " + item.label());
            button.setAlignmentX(Component.LEFT_ALIGNMENT);
            button.setMaximumSize(new Dimension(Integer.MAX_VALUE, 44));
            button.addActionListener(e -> onNavigate.accept(item.key()));
            buttons.put(item.key(), button);
            add(button);
            add(Box.createRigidArea(new Dimension(0, 3)));
        }

        add(Box.createVerticalGlue());
        add(buildUserCard(user, admin));
        add(Box.createRigidArea(new Dimension(0, 12)));

        JButton logout = new JButton("\u21AA   Log out");
        logout.setFont(Theme.bold(12.5f));
        logout.setForeground(new Color(0xC7DCF4));
        logout.setHorizontalAlignment(javax.swing.SwingConstants.LEFT);
        logout.setBorder(new EmptyBorder(8, 18, 8, 18));
        logout.setContentAreaFilled(false);
        logout.setFocusPainted(false);
        logout.setBorderPainted(false);
        logout.setAlignmentX(Component.LEFT_ALIGNMENT);
        logout.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        logout.addActionListener(e -> onLogout.run());
        add(logout);

        JLabel version = Ui.label("AeroReserve  v1.0.0", Theme.regular(9.5f), new Color(0x7FA5D4));
        version.setBorder(new EmptyBorder(10, 18, 0, 0));
        version.setAlignmentX(Component.LEFT_ALIGNMENT);
        add(version);
    }

    private JPanel buildBrand(boolean admin) {
        JPanel panel = new JPanel();
        panel.setOpaque(false);
        panel.setLayout(new BoxLayout(panel, BoxLayout.Y_AXIS));
        panel.setAlignmentX(Component.LEFT_ALIGNMENT);
        panel.setBorder(new EmptyBorder(0, 8, 0, 8));

        JPanel mark = new JPanel(new BorderLayout());
        mark.setOpaque(false);
        JLabel plane = new JLabel("\u2708");
        plane.setFont(Theme.bold(26));
        plane.setForeground(Color.WHITE);
        JLabel name = new JLabel("AeroReserve");
        name.setFont(Theme.bold(21));
        name.setForeground(Color.WHITE);
        mark.add(plane, BorderLayout.WEST);
        mark.add(name, BorderLayout.CENTER);
        mark.setMaximumSize(new Dimension(Integer.MAX_VALUE, 38));
        panel.add(mark);
        panel.add(Box.createRigidArea(new Dimension(0, 6)));

        PillLabel role = new PillLabel(admin ? "ADMIN CONSOLE" : "PASSENGER PORTAL",
                admin ? new Color(0xFDE68A) : new Color(0xB9E6FF),
                admin ? new Color(255, 255, 255, 22) : new Color(255, 255, 255, 20));
        role.setFont(Theme.bold(9.5f));
        role.setAlignmentX(Component.LEFT_ALIGNMENT);
        panel.add(role);
        return panel;
    }

    private JPanel buildUserCard(User user, boolean admin) {
        RoundedPanel card = new RoundedPanel(new BorderLayout(10, 0),
                new Color(255, 255, 255, 18), 14, false);
        card.setBorder(new EmptyBorder(12, 12, 12, 12));
        card.setAlignmentX(Component.LEFT_ALIGNMENT);
        card.setMaximumSize(new Dimension(Integer.MAX_VALUE, 66));

        GlyphBadge avatar = new GlyphBadge(user.getInitials(),
                new Color(255, 255, 255, 35), Color.WHITE, 38, true);
        card.add(avatar, BorderLayout.WEST);

        JPanel text = new JPanel();
        text.setOpaque(false);
        text.setLayout(new BoxLayout(text, BoxLayout.Y_AXIS));
        JLabel name = Ui.label(user.getFullName(), Theme.bold(12.5f), Color.WHITE);
        JLabel role = Ui.label(admin ? "Administrator" : "Passenger",
                Theme.regular(10.5f), new Color(0x9FC2E8));
        text.add(name);
        text.add(Box.createRigidArea(new Dimension(0, 2)));
        text.add(role);
        card.add(text, BorderLayout.CENTER);
        return card;
    }

    public void select(String key) {
        buttons.forEach((navKey, button) -> button.setSelectedState(navKey.equals(key)));
    }

    public record NavItem(String key, String label, String glyph) {
    }
}
