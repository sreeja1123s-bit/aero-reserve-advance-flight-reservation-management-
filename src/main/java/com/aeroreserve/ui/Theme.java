package com.aeroreserve.ui;

import com.formdev.flatlaf.FlatLightLaf;

import javax.swing.BorderFactory;
import javax.swing.UIManager;
import java.awt.Color;
import java.awt.Font;
import java.awt.GraphicsEnvironment;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;

/**
 * Central visual language for AeroReserve: a professional airline palette (deep blue, white,
 * sky accent) plus FlatLaf component defaults and reusable font helpers.
 */
public final class Theme {

    public static final Color PRIMARY = new Color(0x0B3C7A);
    public static final Color PRIMARY_DARK = new Color(0x062B5B);
    public static final Color BLUE = new Color(0x1565C0);
    public static final Color ACCENT = new Color(0x00A8E8);
    public static final Color ACCENT_SOFT = new Color(0xE3F4FD);
    public static final Color BG = new Color(0xF3F7FC);
    public static final Color CARD = Color.WHITE;
    public static final Color TEXT = new Color(0x0F172A);
    public static final Color MUTED = new Color(0x64748B);
    public static final Color SUBTLE = new Color(0x94A3B8);
    public static final Color BORDER = new Color(0xDCE6F2);
    public static final Color SOFT_BLUE = new Color(0xEAF2FC);
    public static final Color SUCCESS = new Color(0x16A34A);
    public static final Color SUCCESS_BG = new Color(0xDCFCE7);
    public static final Color WARNING = new Color(0xD97706);
    public static final Color WARNING_BG = new Color(0xFEF3C7);
    public static final Color DANGER = new Color(0xDC2626);
    public static final Color DANGER_BG = new Color(0xFEE2E2);
    public static final Color GOLD = new Color(0xB7791F);
    public static final Color GOLD_BG = new Color(0xFDF3D7);
    public static final Color SIDEBAR = new Color(0x082F63);

    private static final String FAMILY = pickFontFamily();

    private Theme() {
    }

    public static void install() {
        FlatLightLaf.setup();
        UIManager.put("defaultFont", font(Font.PLAIN, 14));
        UIManager.put("Component.arc", 14);
        UIManager.put("Button.arc", 14);
        UIManager.put("TextComponent.arc", 12);
        UIManager.put("Component.focusWidth", 1);
        UIManager.put("Component.innerFocusWidth", 1);
        UIManager.put("Component.focusColor", ACCENT);
        UIManager.put("Component.borderColor", BORDER);
        UIManager.put("Component.disabledBorderColor", new Color(0xE2E8F0));
        UIManager.put("Panel.background", BG);
        UIManager.put("OptionPane.background", CARD);
        UIManager.put("OptionPane.messageForeground", TEXT);
        UIManager.put("Label.foreground", TEXT);
        UIManager.put("Table.background", CARD);
        UIManager.put("Table.alternateRowColor", new Color(0xF8FAFD));
        UIManager.put("Table.showHorizontalLines", true);
        UIManager.put("Table.showVerticalLines", false);
        UIManager.put("Table.gridColor", new Color(0xEDF2F8));
        UIManager.put("Table.selectionBackground", new Color(0xE4F0FF));
        UIManager.put("Table.selectionForeground", TEXT);
        UIManager.put("Table.rowHeight", 42);
        UIManager.put("TableHeader.background", new Color(0xF4F7FB));
        UIManager.put("TableHeader.foreground", MUTED);
        UIManager.put("TableHeader.font", font(Font.BOLD, 12));
        UIManager.put("TableHeader.height", 40);
        UIManager.put("TableHeader.separatorColor", BORDER);
        UIManager.put("ScrollBar.thumbArc", 999);
        UIManager.put("ScrollBar.thumbInsets", new java.awt.Insets(2, 2, 2, 2));
        UIManager.put("ScrollBar.width", 12);
        UIManager.put("ScrollBar.track", new Color(0xF1F5F9));
        UIManager.put("ComboBox.background", CARD);
        UIManager.put("ComboBox.selectionBackground", SOFT_BLUE);
        UIManager.put("ComboBox.selectionForeground", TEXT);
        UIManager.put("Spinner.background", CARD);
        UIManager.put("TextField.background", CARD);
        UIManager.put("PasswordField.background", CARD);
        UIManager.put("ToolTip.background", TEXT);
        UIManager.put("ToolTip.foreground", Color.WHITE);
        UIManager.put("ToolTip.font", font(Font.PLAIN, 12));
        UIManager.put("ProgressBar.foreground", ACCENT);
        UIManager.put("ProgressBar.background", new Color(0xE2E8F0));
        UIManager.put("CheckBox.arc", 6);
        UIManager.put("RadioButton.arc", 999);
        UIManager.put("TabbedPane.showTabSeparators", true);
        UIManager.put("TabbedPane.tabHeight", 36);
        UIManager.put("SplitPane.dividerSize", 1);
        UIManager.put("ScrollPane.border", BorderFactory.createEmptyBorder());
    }

    public static Font font(int style, float size) {
        return new Font(FAMILY, style, Math.round(size));
    }

    public static Font regular(float size) {
        return font(Font.PLAIN, size);
    }

    public static Font bold(float size) {
        return font(Font.BOLD, size);
    }

    public static Color alpha(Color color, int alpha) {
        return new Color(color.getRed(), color.getGreen(), color.getBlue(), alpha);
    }

    public static Color lighten(Color color, float factor) {
        int red = Math.min(255, Math.round(color.getRed() + (255 - color.getRed()) * factor));
        int green = Math.min(255, Math.round(color.getGreen() + (255 - color.getGreen()) * factor));
        int blue = Math.min(255, Math.round(color.getBlue() + (255 - color.getBlue()) * factor));
        return new Color(red, green, blue);
    }

    private static String pickFontFamily() {
        Set<String> available = new HashSet<>(Arrays.asList(
                GraphicsEnvironment.getLocalGraphicsEnvironment().getAvailableFontFamilyNames()));
        for (String candidate : new String[]{"Segoe UI", "Inter", "Noto Sans", "Arial"}) {
            if (available.contains(candidate)) {
                return candidate;
            }
        }
        return Font.SANS_SERIF;
    }
}
