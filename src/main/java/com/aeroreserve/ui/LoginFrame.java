package com.aeroreserve.ui;

import com.aeroreserve.AppContext;
import com.aeroreserve.controller.AuthController;
import com.aeroreserve.model.User;
import com.aeroreserve.ui.components.GlyphBadge;
import com.aeroreserve.ui.components.PillLabel;
import com.aeroreserve.ui.components.RoundedPanel;
import com.aeroreserve.utils.AppException;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JPasswordField;
import javax.swing.JTextField;
import javax.swing.SwingConstants;
import javax.swing.border.EmptyBorder;
import java.awt.BorderLayout;
import java.awt.CardLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.GradientPaint;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GridBagLayout;
import java.awt.RenderingHints;
import java.awt.geom.Path2D;
import java.util.Arrays;

/**
 * Combined sign-in and account-creation screen.
 */
public class LoginFrame extends JFrame {

    private static final String LOGIN_CARD = "login";
    private static final String REGISTER_CARD = "register";

    private final AppContext context;
    private final AuthController authController;

    private final CardLayout cardLayout = new CardLayout();
    private final JPanel cardPanel = new JPanel(cardLayout);
    private JLabel loginError;
    private JLabel registerError;

    private JTextField loginEmail;
    private JPasswordField loginPassword;
    private JButton loginButton;

    private JTextField registerName;
    private JTextField registerEmail;
    private JTextField registerPhone;
    private JPasswordField registerPassword;
    private JPasswordField registerConfirm;
    private JButton registerButton;

    public LoginFrame(AppContext context) {
        this.context = context;
        this.authController = context.getAuthController();
        setTitle("AeroReserve - Sign in");
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setMinimumSize(new Dimension(1040, 720));
        setSize(1180, 780);
        setLocationRelativeTo(null);
        setLayout(new BorderLayout());
        add(new BrandPanel(), BorderLayout.WEST);
        add(buildFormArea(), BorderLayout.CENTER);
    }

    public static void showLogin(AppContext context) {
        new LoginFrame(context).setVisible(true);
    }

    // ------------------------------------------------------------------ form shell

    private JPanel buildFormArea() {
        JPanel area = new JPanel(new GridBagLayout());
        area.setBackground(Theme.BG);
        area.setBorder(new EmptyBorder(24, 24, 24, 24));

        RoundedPanel card = new RoundedPanel(new BorderLayout(), Color.WHITE, 22, true);
        card.setBorder(new EmptyBorder(26, 34, 26, 34));
        card.setPreferredSize(new Dimension(460, 0));

        cardPanel.setOpaque(false);
        cardPanel.add(buildLoginPanel(), LOGIN_CARD);
        cardPanel.add(buildRegisterPanel(), REGISTER_CARD);
        card.add(cardPanel, BorderLayout.CENTER);
        area.add(card);
        return area;
    }

    private JPanel buildLoginPanel() {
        JPanel panel = new JPanel();
        panel.setOpaque(false);
        panel.setLayout(new BoxLayout(panel, BoxLayout.Y_AXIS));

        JLabel eyebrow = Ui.label("WELCOME ABOARD", Theme.bold(10.5f), Theme.ACCENT);
        eyebrow.setAlignmentX(Component.LEFT_ALIGNMENT);
        panel.add(eyebrow);
        panel.add(Box.createRigidArea(new Dimension(0, 8)));

        JLabel title = Ui.label("Sign in to AeroReserve", Theme.bold(25), Theme.TEXT);
        title.setAlignmentX(Component.LEFT_ALIGNMENT);
        panel.add(title);
        panel.add(Box.createRigidArea(new Dimension(0, 6)));

        JLabel subtitle = Ui.label("<html>Manage bookings, choose seats and travel with ease.</html>",
                Theme.regular(12.5f), Theme.MUTED);
        subtitle.setAlignmentX(Component.LEFT_ALIGNMENT);
        panel.add(subtitle);
        panel.add(Box.createRigidArea(new Dimension(0, 18)));

        loginError = Ui.errorLabel();
        loginError.setAlignmentX(Component.LEFT_ALIGNMENT);
        panel.add(loginError);

        loginEmail = Ui.textField("you@example.com");
        addField(panel, "Email address", loginEmail);

        loginPassword = Ui.passwordField("Your password");
        JPanel passwordRow = new JPanel(new BorderLayout(8, 0));
        passwordRow.setOpaque(false);
        passwordRow.add(loginPassword, BorderLayout.CENTER);
        JCheckBox show = showPasswordToggle(loginPassword);
        passwordRow.add(show, BorderLayout.EAST);
        addField(panel, "Password", passwordRow);

        panel.add(Box.createRigidArea(new Dimension(0, 4)));
        loginButton = Ui.primaryButton("Sign in");
        loginButton.setAlignmentX(Component.LEFT_ALIGNMENT);
        loginButton.setMaximumSize(new Dimension(Integer.MAX_VALUE, 44));
        loginButton.setPreferredSize(new Dimension(360, 44));
        loginButton.addActionListener(e -> performLogin());
        loginPassword.addActionListener(e -> performLogin());
        panel.add(loginButton);
        panel.add(Box.createRigidArea(new Dimension(0, 14)));

        JPanel switchRow = new JPanel();
        switchRow.setOpaque(false);
        switchRow.setLayout(new BoxLayout(switchRow, BoxLayout.X_AXIS));
        switchRow.setAlignmentX(Component.LEFT_ALIGNMENT);
        switchRow.add(Ui.muted("New to AeroReserve?"));
        switchRow.add(Box.createRigidArea(new Dimension(4, 0)));
        JButton create = Ui.linkButton("Create an account");
        create.addActionListener(e -> showRegister());
        switchRow.add(create);
        switchRow.add(Box.createHorizontalGlue());
        panel.add(switchRow);
        panel.add(Box.createRigidArea(new Dimension(0, 18)));

        panel.add(buildDemoPanel());
        return panel;
    }

    private JPanel buildDemoPanel() {
        RoundedPanel panel = new RoundedPanel(new BorderLayout(), Theme.SOFT_BLUE, 14, false);
        panel.setBorder(new EmptyBorder(12, 14, 12, 14));
        panel.setAlignmentX(Component.LEFT_ALIGNMENT);
        panel.setMaximumSize(new Dimension(Integer.MAX_VALUE, 108));

        JLabel title = Ui.label("Demo accounts", Theme.bold(11), Theme.PRIMARY);
        JLabel hint = Ui.label("Use a test account to explore instantly.", Theme.regular(10.5f), Theme.MUTED);
        JPanel top = new JPanel();
        top.setOpaque(false);
        top.setLayout(new BoxLayout(top, BoxLayout.Y_AXIS));
        top.add(title);
        top.add(hint);
        panel.add(top, BorderLayout.NORTH);

        JPanel buttons = new JPanel();
        buttons.setOpaque(false);
        buttons.setLayout(new BoxLayout(buttons, BoxLayout.X_AXIS));
        JButton passenger = Ui.smallButton("Passenger demo");
        passenger.addActionListener(e -> fillDemo("demo@aeroreserve.com", "User@123"));
        JButton admin = Ui.smallButton("Administrator demo");
        admin.addActionListener(e -> fillDemo("admin@aeroreserve.com", "Admin@123"));
        buttons.add(passenger);
        buttons.add(Box.createRigidArea(new Dimension(8, 0)));
        buttons.add(admin);
        buttons.add(Box.createHorizontalGlue());
        JPanel wrapper = new JPanel(new BorderLayout());
        wrapper.setOpaque(false);
        wrapper.setBorder(new EmptyBorder(8, 0, 0, 0));
        wrapper.add(buttons, BorderLayout.WEST);
        panel.add(wrapper, BorderLayout.CENTER);
        return panel;
    }

    private JPanel buildRegisterPanel() {
        JPanel panel = new JPanel();
        panel.setOpaque(false);
        panel.setLayout(new BoxLayout(panel, BoxLayout.Y_AXIS));

        JLabel eyebrow = Ui.label("CREATE YOUR ACCOUNT", Theme.bold(10.5f), Theme.ACCENT);
        eyebrow.setAlignmentX(Component.LEFT_ALIGNMENT);
        panel.add(eyebrow);
        panel.add(Box.createRigidArea(new Dimension(0, 8)));

        JLabel title = Ui.label("Join AeroReserve", Theme.bold(25), Theme.TEXT);
        title.setAlignmentX(Component.LEFT_ALIGNMENT);
        panel.add(title);
        panel.add(Box.createRigidArea(new Dimension(0, 6)));

        JLabel subtitle = Ui.label("Create a free account and start booking in seconds.",
                Theme.regular(12.5f), Theme.MUTED);
        subtitle.setAlignmentX(Component.LEFT_ALIGNMENT);
        panel.add(subtitle);
        panel.add(Box.createRigidArea(new Dimension(0, 14)));

        registerError = Ui.errorLabel();
        registerError.setAlignmentX(Component.LEFT_ALIGNMENT);
        panel.add(registerError);

        registerName = Ui.textField("Full name");
        addCompactField(panel, "Full name", registerName);
        registerEmail = Ui.textField("you@example.com");
        addCompactField(panel, "Email address", registerEmail);
        registerPhone = Ui.textField("10-digit mobile number");
        addCompactField(panel, "Phone number", registerPhone);

        registerPassword = Ui.passwordField("Create a password");
        JPanel passwordRow = new JPanel(new BorderLayout(8, 0));
        passwordRow.setOpaque(false);
        passwordRow.add(registerPassword, BorderLayout.CENTER);
        passwordRow.add(showPasswordToggle(registerPassword), BorderLayout.EAST);
        addCompactField(panel, "Password", passwordRow);

        registerConfirm = Ui.passwordField("Repeat password");
        addCompactField(panel, "Confirm password", registerConfirm);

        JLabel policy = Ui.label("<html>At least 8 characters with upper/lower case, a digit and a special character.</html>",
                Theme.regular(10f), Theme.SUBTLE);
        policy.setAlignmentX(Component.LEFT_ALIGNMENT);
        policy.setBorder(new EmptyBorder(0, 2, 8, 2));
        panel.add(policy);

        registerButton = Ui.primaryButton("Create account");
        registerButton.setAlignmentX(Component.LEFT_ALIGNMENT);
        registerButton.setMaximumSize(new Dimension(Integer.MAX_VALUE, 44));
        registerButton.addActionListener(e -> performRegistration());
        registerConfirm.addActionListener(e -> performRegistration());
        panel.add(registerButton);
        panel.add(Box.createRigidArea(new Dimension(0, 12)));

        JPanel switchRow = new JPanel();
        switchRow.setOpaque(false);
        switchRow.setLayout(new BoxLayout(switchRow, BoxLayout.X_AXIS));
        switchRow.setAlignmentX(Component.LEFT_ALIGNMENT);
        switchRow.add(Ui.muted("Already have an account?"));
        switchRow.add(Box.createRigidArea(new Dimension(4, 0)));
        JButton back = Ui.linkButton("Sign in");
        back.addActionListener(e -> showLoginCard());
        switchRow.add(back);
        switchRow.add(Box.createHorizontalGlue());
        panel.add(switchRow);
        return panel;
    }

    private void addField(JPanel panel, String label, java.awt.Component field) {
        JPanel wrapper = Ui.labeled(label, (javax.swing.JComponent) field);
        wrapper.setAlignmentX(Component.LEFT_ALIGNMENT);
        wrapper.setMaximumSize(new Dimension(Integer.MAX_VALUE, 72));
        if (field instanceof JTextField textField) {
            textField.setMaximumSize(new Dimension(Integer.MAX_VALUE, 42));
        }
        if (field instanceof JPanel row) {
            row.setMaximumSize(new Dimension(Integer.MAX_VALUE, 42));
        }
        panel.add(wrapper);
        panel.add(Box.createRigidArea(new Dimension(0, 6)));
    }

    private void addCompactField(JPanel panel, String label, java.awt.Component field) {
        JLabel caption = Ui.label(label, Theme.bold(11f), Theme.MUTED);
        caption.setAlignmentX(Component.LEFT_ALIGNMENT);
        caption.setBorder(new EmptyBorder(0, 2, 3, 0));
        panel.add(caption);
        if (field instanceof JTextField textField) {
            textField.setMaximumSize(new Dimension(Integer.MAX_VALUE, 38));
            textField.setPreferredSize(new Dimension(360, 38));
            textField.setAlignmentX(Component.LEFT_ALIGNMENT);
            panel.add(textField);
        } else if (field instanceof JPanel row) {
            row.setMaximumSize(new Dimension(Integer.MAX_VALUE, 38));
            row.setAlignmentX(Component.LEFT_ALIGNMENT);
            panel.add(row);
        }
        panel.add(Box.createRigidArea(new Dimension(0, 4)));
    }

    private JCheckBox showPasswordToggle(JPasswordField passwordField) {
        JCheckBox show = new JCheckBox("Show");
        show.setOpaque(false);
        show.setFont(Theme.regular(10.5f));
        show.setForeground(Theme.MUTED);
        show.setFocusPainted(false);
        show.addActionListener(e -> passwordField.setEchoChar(show.isSelected()
                ? (char) 0 : '\u2022'));
        return show;
    }

    // ------------------------------------------------------------------ actions

    private void showRegister() {
        Ui.clearError(registerError);
        cardLayout.show(cardPanel, REGISTER_CARD);
        registerName.requestFocusInWindow();
    }

    private void showLoginCard() {
        Ui.clearError(loginError);
        cardLayout.show(cardPanel, LOGIN_CARD);
        loginEmail.requestFocusInWindow();
    }

    private void fillDemo(String email, String password) {
        loginEmail.setText(email);
        loginPassword.setText(password);
        cardLayout.show(cardPanel, LOGIN_CARD);
        loginButton.requestFocusInWindow();
    }

    private void performLogin() {
        Ui.clearError(loginError);
        char[] password = loginPassword.getPassword();
        try {
            setLoginBusy(true);
            User user = authController.login(loginEmail.getText(), password);
            context.setCurrentUser(user);
            openHome(user);
        } catch (AppException e) {
            Ui.showError(loginError, e.getMessage());
        } catch (RuntimeException e) {
            Ui.showError(loginError, "Unable to sign in: " + e.getMessage());
        } finally {
            Arrays.fill(password, '\0');
            setLoginBusy(false);
        }
    }

    private void performRegistration() {
        Ui.clearError(registerError);
        char[] password = registerPassword.getPassword();
        char[] confirm = registerConfirm.getPassword();
        try {
            setRegisterBusy(true);
            User user = authController.register(registerName.getText(), registerEmail.getText(),
                    registerPhone.getText(), password, confirm);
            context.setCurrentUser(user);
            openHome(user);
        } catch (AppException e) {
            Ui.showError(registerError, e.getMessage());
        } catch (RuntimeException e) {
            Ui.showError(registerError, "Unable to create the account: " + e.getMessage());
        } finally {
            Arrays.fill(password, '\0');
            Arrays.fill(confirm, '\0');
            setRegisterBusy(false);
        }
    }

    private void setLoginBusy(boolean busy) {
        loginButton.setEnabled(!busy);
        loginButton.setText(busy ? "Signing in..." : "Sign in");
    }

    private void setRegisterBusy(boolean busy) {
        registerButton.setEnabled(!busy);
        registerButton.setText(busy ? "Creating account..." : "Create account");
    }

    private void openHome(User user) {
        dispose();
        if (user.isAdmin()) {
            new AdminFrame(context).setVisible(true);
        } else {
            new MainFrame(context).setVisible(true);
        }
    }

    // ------------------------------------------------------------------ brand panel

    private static class BrandPanel extends JPanel {

        BrandPanel() {
            setLayout(new BorderLayout());
            setPreferredSize(new Dimension(492, 0));
            setBorder(new EmptyBorder(38, 40, 32, 40));
            setOpaque(false);

            add(buildTop(), BorderLayout.NORTH);
            add(buildMiddle(), BorderLayout.CENTER);
            add(buildBottom(), BorderLayout.SOUTH);
        }

        private JPanel buildTop() {
            JPanel panel = new JPanel();
            panel.setOpaque(false);
            panel.setLayout(new BoxLayout(panel, BoxLayout.X_AXIS));
            GlyphBadge badge = new GlyphBadge("\u2708", new Color(255, 255, 255, 36),
                    Color.WHITE, 42, true);
            panel.add(badge);
            panel.add(Box.createRigidArea(new Dimension(12, 0)));
            JLabel name = Ui.label("AeroReserve", Theme.bold(23), Color.WHITE);
            panel.add(name);
            panel.add(Box.createHorizontalGlue());
            PillLabel version = new PillLabel("v1.0", new Color(0xD8EEFF),
                    new Color(255, 255, 255, 26));
            panel.add(version);
            return panel;
        }

        private JPanel buildMiddle() {
            JPanel panel = new JPanel();
            panel.setOpaque(false);
            panel.setLayout(new BoxLayout(panel, BoxLayout.Y_AXIS));

            panel.add(Box.createVerticalGlue());
            JLabel eyebrow = Ui.label("FLY SMARTER, BOOK FASTER", Theme.bold(10.5f),
                    new Color(0x9ED8F6));
            eyebrow.setAlignmentX(Component.LEFT_ALIGNMENT);
            panel.add(eyebrow);
            panel.add(Box.createRigidArea(new Dimension(0, 14)));

            JLabel headline = Ui.label("<html>Your next journey<br>starts right here.</html>",
                    Theme.bold(35), Color.WHITE);
            headline.setAlignmentX(Component.LEFT_ALIGNMENT);
            panel.add(headline);
            panel.add(Box.createRigidArea(new Dimension(0, 12)));

            JLabel sub = Ui.label("<html>Search real schedules, pick your favourite seat,<br>"
                            + "pay securely and get your e-ticket instantly.</html>",
                    Theme.regular(13), new Color(0xC7E3F8));
            sub.setAlignmentX(Component.LEFT_ALIGNMENT);
            panel.add(sub);
            panel.add(Box.createRigidArea(new Dimension(0, 28)));

            panel.add(feature("Live flight search across 10 airports"));
            panel.add(feature("Interactive seat map with cabin classes"));
            panel.add(feature("Transparent fares, add-ons and refunds"));
            panel.add(feature("Downloadable PDF e-tickets"));
            panel.add(Box.createVerticalGlue());
            return panel;
        }

        private JPanel feature(String text) {
            JPanel row = new JPanel();
            row.setOpaque(false);
            row.setLayout(new BoxLayout(row, BoxLayout.X_AXIS));
            row.setAlignmentX(Component.LEFT_ALIGNMENT);
            GlyphBadge check = new GlyphBadge("\u2713", new Color(255, 255, 255, 28),
                    new Color(0x9EF0C1), 22, true);
            row.add(check);
            row.add(Box.createRigidArea(new Dimension(10, 0)));
            JLabel label = Ui.label(text, Theme.regular(12.5f), new Color(0xE2F1FD));
            row.add(label);
            row.setMaximumSize(new Dimension(Integer.MAX_VALUE, 30));
            row.setBorder(new EmptyBorder(4, 0, 4, 0));
            return row;
        }

        private JPanel buildBottom() {
            JPanel panel = new JPanel();
            panel.setOpaque(false);
            panel.setLayout(new BoxLayout(panel, BoxLayout.Y_AXIS));
            JLabel line = Ui.label("B.Tech academic project  \u00B7  Java 17  \u00B7  Swing  \u00B7  SQLite",
                    Theme.regular(10f), new Color(0x8FB8DD));
            line.setAlignmentX(Component.LEFT_ALIGNMENT);
            panel.add(line);
            JLabel note = Ui.label("Payments are simulated. No real money is charged.",
                    Theme.regular(10f), new Color(0x8FB8DD));
            note.setAlignmentX(Component.LEFT_ALIGNMENT);
            panel.add(note);
            return panel;
        }

        @Override
        protected void paintComponent(Graphics graphics) {
            Graphics2D g2 = (Graphics2D) graphics.create();
            try {
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g2.setPaint(new GradientPaint(0, 0, Theme.PRIMARY_DARK,
                        getWidth(), getHeight(), new Color(0x0D5AA8)));
                g2.fillRect(0, 0, getWidth(), getHeight());

                g2.setColor(new Color(255, 255, 255, 10));
                g2.fillOval(-140, -120, 420, 420);
                g2.fillOval(getWidth() - 220, getHeight() - 260, 430, 430);
                g2.setColor(new Color(255, 255, 255, 7));
                g2.fillOval(getWidth() - 340, 80, 300, 300);

                // Dotted flight path and aircraft silhouette.
                g2.setColor(new Color(255, 255, 255, 55));
                g2.setStroke(new java.awt.BasicStroke(1.5f,
                        java.awt.BasicStroke.CAP_ROUND, java.awt.BasicStroke.JOIN_ROUND,
                        1f, new float[]{4f, 7f}, 0f));
                g2.drawArc(-60, getHeight() - 280, getWidth() + 120, 300, 210, 105);

                Path2D plane = new Path2D.Double();
                plane.moveTo(0, 14);
                plane.lineTo(34, 4);
                plane.lineTo(24, -8);
                plane.lineTo(40, -14);
                plane.lineTo(2, -8);
                plane.lineTo(-24, -22);
                plane.lineTo(-30, -16);
                plane.lineTo(-8, 0);
                plane.lineTo(-30, 8);
                plane.lineTo(-28, 14);
                plane.lineTo(0, 14);
                plane.closePath();
                g2.translate(getWidth() - 150, getHeight() - 150);
                g2.rotate(Math.toRadians(-18));
                g2.setColor(new Color(255, 255, 255, 20));
                g2.fill(plane);
            } finally {
                g2.dispose();
            }
        }
    }
}
