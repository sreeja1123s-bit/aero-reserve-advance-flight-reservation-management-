package com.aeroreserve.ui;

import com.aeroreserve.model.BookingStatus;
import com.aeroreserve.model.FlightStatus;
import com.aeroreserve.ui.components.PillLabel;
import com.aeroreserve.ui.components.RoundedPanel;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JPasswordField;
import javax.swing.JScrollPane;
import javax.swing.JSpinner;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.SpinnerDateModel;
import javax.swing.border.EmptyBorder;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.TableCellRenderer;
import javax.swing.table.TableModel;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Cursor;
import java.awt.Desktop;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.Insets;
import java.awt.LayoutManager;
import java.nio.file.Files;
import java.nio.file.Path;
import java.text.SimpleDateFormat;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Calendar;
import java.util.Date;
import java.util.Locale;

/**
 * Factory helpers for consistent Swing components across all screens.
 */
public final class Ui {

    private Ui() {
    }

    // ------------------------------------------------------------------ typography

    public static JLabel label(String text, Font font, Color color) {
        JLabel label = new JLabel(text);
        label.setFont(font);
        label.setForeground(color);
        return label;
    }

    public static JLabel title(String text) {
        return label(text, Theme.bold(28), Theme.TEXT);
    }

    public static JLabel heading(String text) {
        return label(text, Theme.bold(20), Theme.TEXT);
    }

    public static JLabel subheading(String text) {
        return label(text, Theme.bold(15), Theme.TEXT);
    }

    public static JLabel body(String text) {
        return label(text, Theme.regular(13.5f), Theme.TEXT);
    }

    public static JLabel muted(String text) {
        return label(text, Theme.regular(12.5f), Theme.MUTED);
    }

    public static JLabel small(String text) {
        return label(text, Theme.regular(11.5f), Theme.MUTED);
    }

    public static JLabel tinyBold(String text) {
        return label(text, Theme.bold(10.5f), Theme.MUTED);
    }

    public static JLabel sectionLabel(String text) {
        JLabel label = label(text.toUpperCase(Locale.ROOT), Theme.bold(10.5f), Theme.MUTED);
        label.setBorder(new EmptyBorder(0, 0, 6, 0));
        return label;
    }

    // ------------------------------------------------------------------ buttons

    public static JButton primaryButton(String text) {
        JButton button = baseButton(text);
        button.setBackground(Theme.PRIMARY);
        button.setForeground(Color.WHITE);
        button.putClientProperty("JButton.hoverBackground", Theme.BLUE);
        button.putClientProperty("JButton.pressedBackground", Theme.PRIMARY_DARK);
        return button;
    }

    public static JButton accentButton(String text) {
        JButton button = baseButton(text);
        button.setBackground(Theme.ACCENT);
        button.setForeground(Color.WHITE);
        button.putClientProperty("JButton.hoverBackground", new Color(0x0094CD));
        return button;
    }

    public static JButton secondaryButton(String text) {
        JButton button = baseButton(text);
        button.setBackground(Theme.SOFT_BLUE);
        button.setForeground(Theme.PRIMARY);
        button.putClientProperty("JButton.hoverBackground", new Color(0xDCEBFA));
        button.putClientProperty("JButton.pressedBackground", new Color(0xCEE2F8));
        return button;
    }

    public static JButton dangerButton(String text) {
        JButton button = baseButton(text);
        button.setBackground(Theme.DANGER);
        button.setForeground(Color.WHITE);
        button.putClientProperty("JButton.hoverBackground", new Color(0xB91C1C));
        return button;
    }

    public static JButton ghostButton(String text) {
        JButton button = baseButton(text);
        button.setBackground(Color.WHITE);
        button.setForeground(Theme.MUTED);
        button.putClientProperty("JButton.hoverBackground", new Color(0xF1F5F9));
        return button;
    }

    public static JButton linkButton(String text) {
        JButton button = new JButton(text);
        button.setFont(Theme.bold(12.5f));
        button.setForeground(Theme.BLUE);
        button.setContentAreaFilled(false);
        button.setBorder(new EmptyBorder(4, 4, 4, 4));
        button.setFocusPainted(false);
        button.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        button.putClientProperty("JButton.buttonType", "borderless");
        return button;
    }

    private static JButton baseButton(String text) {
        JButton button = new JButton(text);
        button.setFont(Theme.bold(13f));
        button.setBorder(new EmptyBorder(10, 18, 10, 18));
        button.setFocusPainted(false);
        button.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        button.putClientProperty("JButton.buttonType", "roundRect");
        return button;
    }

    public static JButton smallButton(String text) {
        JButton button = baseButton(text);
        button.setFont(Theme.bold(11.5f));
        button.setBorder(new EmptyBorder(6, 12, 6, 12));
        button.setBackground(Theme.SOFT_BLUE);
        button.setForeground(Theme.PRIMARY);
        return button;
    }

    // ------------------------------------------------------------------ inputs

    public static JTextField textField(String placeholder) {
        JTextField field = new JTextField();
        styleField(field, placeholder);
        return field;
    }

    public static JTextField textField(String placeholder, int columns) {
        JTextField field = new JTextField(columns);
        styleField(field, placeholder);
        return field;
    }

    public static JPasswordField passwordField(String placeholder) {
        JPasswordField field = new JPasswordField();
        styleField(field, placeholder);
        return field;
    }

    private static void styleField(JTextField field, String placeholder) {
        field.setFont(Theme.regular(13.5f));
        field.setMargin(new Insets(7, 10, 7, 10));
        field.setPreferredSize(new Dimension(220, 40));
        field.putClientProperty("JTextField.placeholderText", placeholder);
        field.putClientProperty("JTextField.showClearButton", Boolean.TRUE);
    }

    public static <T> JComboBox<T> combo() {
        JComboBox<T> combo = new JComboBox<>();
        combo.setFont(Theme.regular(13.5f));
        combo.setPreferredSize(new Dimension(200, 40));
        combo.setBackground(Color.WHITE);
        return combo;
    }

    public static JSpinner dateSpinner(LocalDate initialDate) {
        Calendar calendar = Calendar.getInstance();
        calendar.setTimeZone(java.util.TimeZone.getDefault());
        Date initial = Date.from(initialDate.atStartOfDay(ZoneId.systemDefault()).toInstant());
        SpinnerDateModel model = new SpinnerDateModel(initial, null, null, Calendar.DAY_OF_MONTH);
        JSpinner spinner = new JSpinner(model);
        JSpinner.DateEditor editor = new JSpinner.DateEditor(spinner, "EEE, dd MMM yyyy");
        editor.getTextField().setFont(Theme.regular(13f));
        spinner.setEditor(editor);
        spinner.setPreferredSize(new Dimension(180, 40));
        return spinner;
    }

    public static JSpinner timeSpinner(String pattern) {
        Calendar calendar = Calendar.getInstance();
        calendar.set(Calendar.HOUR_OF_DAY, 9);
        calendar.set(Calendar.MINUTE, 0);
        calendar.set(Calendar.SECOND, 0);
        SpinnerDateModel model = new SpinnerDateModel(calendar.getTime(), null, null, Calendar.MINUTE);
        JSpinner spinner = new JSpinner(model);
        JSpinner.DateEditor editor = new JSpinner.DateEditor(spinner, pattern);
        editor.getTextField().setFont(Theme.regular(13f));
        spinner.setEditor(editor);
        spinner.setPreferredSize(new Dimension(120, 40));
        return spinner;
    }

    public static LocalDate dateFromSpinner(JSpinner spinner) {
        Date date = (Date) spinner.getValue();
        return date.toInstant().atZone(ZoneId.systemDefault()).toLocalDate();
    }

    public static java.time.LocalTime timeFromSpinner(JSpinner spinner) {
        Date date = (Date) spinner.getValue();
        return date.toInstant().atZone(ZoneId.systemDefault()).toLocalTime();
    }

    public static void setDateSpinner(JSpinner spinner, LocalDate date) {
        spinner.setValue(Date.from(date.atStartOfDay(ZoneId.systemDefault()).toInstant()));
    }

    public static void setTimeSpinner(JSpinner spinner, java.time.LocalTime time) {
        Calendar calendar = Calendar.getInstance();
        calendar.set(Calendar.HOUR_OF_DAY, time.getHour());
        calendar.set(Calendar.MINUTE, time.getMinute());
        calendar.set(Calendar.SECOND, 0);
        spinner.setValue(calendar.getTime());
    }

    public static JPanel labeled(String label, JComponent component) {
        JPanel panel = new JPanel();
        panel.setOpaque(false);
        panel.setLayout(new BoxLayout(panel, BoxLayout.Y_AXIS));
        JLabel caption = label(label, Theme.bold(11.5f), Theme.MUTED);
        caption.setBorder(new EmptyBorder(0, 2, 6, 0));
        caption.setAlignmentX(Component.LEFT_ALIGNMENT);
        component.setAlignmentX(Component.LEFT_ALIGNMENT);
        panel.add(caption);
        panel.add(component);
        return panel;
    }

    // ------------------------------------------------------------------ layout

    public static JPanel vertical(int gap) {
        JPanel panel = new JPanel();
        panel.setOpaque(false);
        panel.setLayout(new BoxLayout(panel, BoxLayout.Y_AXIS));
        if (gap > 0) {
            panel.setBorder(new EmptyBorder(0, 0, 0, 0));
        }
        return panel;
    }

    public static JPanel horizontal(int gap) {
        JPanel panel = new JPanel();
        panel.setOpaque(false);
        panel.setLayout(new BoxLayout(panel, BoxLayout.X_AXIS));
        return panel;
    }

    public static Component space(int width, int height) {
        return Box.createRigidArea(new Dimension(width, height));
    }

    public static JPanel wrap(Component component, int top, int left, int bottom, int right) {
        JPanel panel = new JPanel(new BorderLayout());
        panel.setOpaque(false);
        panel.setBorder(new EmptyBorder(top, left, bottom, right));
        panel.add(component, BorderLayout.CENTER);
        return panel;
    }

    public static JPanel card(LayoutManager layout) {
        RoundedPanel panel = new RoundedPanel(layout, Color.WHITE, 18, true);
        panel.setBorder(new EmptyBorder(20, 20, 20, 20));
        return panel;
    }

    public static JScrollPane scroll(Component view) {
        return scroll(view, false);
    }

    public static JScrollPane scroll(Component view, boolean horizontalAsNeeded) {
        JScrollPane scrollPane = new JScrollPane(view);
        scrollPane.setBorder(BorderFactory.createEmptyBorder());
        scrollPane.setOpaque(false);
        scrollPane.getViewport().setOpaque(false);
        scrollPane.getVerticalScrollBar().setUnitIncrement(18);
        scrollPane.setHorizontalScrollBarPolicy(horizontalAsNeeded
                ? JScrollPane.HORIZONTAL_SCROLLBAR_AS_NEEDED
                : JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
        scrollPane.setVerticalScrollBarPolicy(JScrollPane.VERTICAL_SCROLLBAR_AS_NEEDED);
        return scrollPane;
    }

    public static JScrollPane tableScroll(JTable table) {
        JScrollPane scrollPane = new JScrollPane(table);
        scrollPane.setBorder(BorderFactory.createEmptyBorder());
        scrollPane.getViewport().setBackground(Color.WHITE);
        scrollPane.setBackground(Color.WHITE);
        return scrollPane;
    }

    public static JTable table(TableModel model) {
        JTable table = new JTable(model);
        table.setFont(Theme.regular(13f));
        table.setRowHeight(42);
        table.setShowVerticalLines(false);
        table.setShowHorizontalLines(true);
        table.setGridColor(new Color(0xEDF2F8));
        table.setIntercellSpacing(new Dimension(0, 1));
        table.setSelectionBackground(new Color(0xE4F0FF));
        table.setSelectionForeground(Theme.TEXT);
        table.setFillsViewportHeight(true);
        table.setAutoCreateRowSorter(false);
        table.getTableHeader().setReorderingAllowed(false);
        table.getTableHeader().setPreferredSize(new Dimension(0, 40));
        table.getTableHeader().setFont(Theme.bold(11.5f));
        return table;
    }

    public static JLabel errorLabel() {
        JLabel label = label(" ", Theme.bold(12), Theme.DANGER);
        label.setBorder(new EmptyBorder(4, 2, 4, 2));
        label.setVisible(false);
        return label;
    }

    public static void showError(JLabel label, String message) {
        if (message == null || message.isBlank()) {
            label.setVisible(false);
            return;
        }
        label.setText("<html><body style='width:430px'>" + escape(message) + "</body></html>");
        label.setVisible(true);
    }

    public static void clearError(JLabel label) {
        label.setText(" ");
        label.setVisible(false);
    }

    // ------------------------------------------------------------------ status

    public static Color[] bookingStatusColors(BookingStatus status) {
        if (status == null) {
            return new Color[]{Theme.MUTED, new Color(0xE2E8F0)};
        }
        return switch (status) {
            case CONFIRMED -> new Color[]{Theme.SUCCESS, Theme.SUCCESS_BG};
            case PENDING_PAYMENT -> new Color[]{Theme.WARNING, Theme.WARNING_BG};
            case CANCELLED -> new Color[]{Theme.DANGER, Theme.DANGER_BG};
            case EXPIRED -> new Color[]{Theme.MUTED, new Color(0xE2E8F0)};
        };
    }

    public static Color[] flightStatusColors(FlightStatus status) {
        if (status == null) {
            return new Color[]{Theme.MUTED, new Color(0xE2E8F0)};
        }
        return switch (status) {
            case SCHEDULED -> new Color[]{Theme.SUCCESS, Theme.SUCCESS_BG};
            case DELAYED -> new Color[]{Theme.WARNING, Theme.WARNING_BG};
            case CANCELLED -> new Color[]{Theme.DANGER, Theme.DANGER_BG};
            case DEPARTED -> new Color[]{Theme.MUTED, new Color(0xE2E8F0)};
        };
    }

    public static PillLabel bookingStatusBadge(BookingStatus status) {
        Color[] colors = bookingStatusColors(status);
        return new PillLabel(status == null ? "-" : status.getLabel(), colors[0], colors[1]);
    }

    public static TableCellRenderer statusRenderer() {
        return new DefaultTableCellRenderer() {
            @Override
            public Component getTableCellRendererComponent(JTable table, Object value, boolean selected,
                                                           boolean focused, int row, int column) {
                JPanel wrapper = new JPanel(new BorderLayout());
                wrapper.setOpaque(true);
                wrapper.setBackground(selected ? table.getSelectionBackground() : table.getBackground());
                wrapper.setBorder(new EmptyBorder(7, 8, 7, 8));
                if (value instanceof BookingStatus status) {
                    wrapper.add(bookingStatusBadge(status), BorderLayout.WEST);
                } else if (value instanceof FlightStatus status) {
                    Color[] colors = flightStatusColors(status);
                    wrapper.add(new PillLabel(status.getLabel(), colors[0], colors[1]), BorderLayout.WEST);
                } else {
                    JLabel label = new JLabel(value == null ? "-" : value.toString());
                    label.setForeground(Theme.MUTED);
                    wrapper.add(label, BorderLayout.WEST);
                }
                return wrapper;
            }
        };
    }

    // ------------------------------------------------------------------ dialogs / files

    public static void showError(Component parent, String message) {
        JOptionPane.showMessageDialog(parent, message, "AeroReserve", JOptionPane.ERROR_MESSAGE);
    }

    public static void showInfo(Component parent, String message) {
        JOptionPane.showMessageDialog(parent, message, "AeroReserve", JOptionPane.INFORMATION_MESSAGE);
    }

    public static void showSuccess(Component parent, String message) {
        JOptionPane.showMessageDialog(parent, message, "AeroReserve", JOptionPane.INFORMATION_MESSAGE);
    }

    public static boolean confirm(Component parent, String title, String message) {
        return JOptionPane.showConfirmDialog(parent, message, title,
                JOptionPane.OK_CANCEL_OPTION, JOptionPane.QUESTION_MESSAGE) == JOptionPane.OK_OPTION;
    }

    public static String input(Component parent, String title, String message, String initial) {
        Object result = JOptionPane.showInputDialog(parent, message, title,
                JOptionPane.QUESTION_MESSAGE, null, null, initial);
        return result == null ? null : result.toString();
    }

    public static void openPath(Component parent, Path path) {
        try {
            if (path == null || !Files.exists(path)) {
                showError(parent, "The file could not be found.");
                return;
            }
            if (Desktop.isDesktopSupported() && Desktop.getDesktop().isSupported(Desktop.Action.OPEN)) {
                Desktop.getDesktop().open(path.toFile());
            } else {
                showInfo(parent, "File saved at:\n" + path.toAbsolutePath());
            }
        } catch (Exception e) {
            showInfo(parent, "File saved at:\n" + path.toAbsolutePath()
                    + "\n\nIt could not be opened automatically: " + e.getMessage());
        }
    }

    public static String escape(String value) {
        if (value == null) return "";
        return value.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
    }

    public static String formatDate(Date date) {
        return new SimpleDateFormat("dd MMM yyyy", Locale.ENGLISH).format(date);
    }
}
