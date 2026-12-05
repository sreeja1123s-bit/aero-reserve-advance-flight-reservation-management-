package com.aeroreserve.ui.components;

import com.aeroreserve.model.RevenuePoint;
import com.aeroreserve.ui.Theme;
import com.aeroreserve.utils.Formats;

import javax.swing.JComponent;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.FontMetrics;
import java.awt.GradientPaint;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

/**
 * Lightweight Java2D bar chart for the seven-day revenue trend.
 */
public class BarChartPanel extends JComponent {

    private List<RevenuePoint> data = new ArrayList<>();

    public BarChartPanel() {
        setOpaque(false);
        setPreferredSize(new java.awt.Dimension(0, 222));
    }

    public void setData(List<RevenuePoint> data) {
        this.data = data == null ? new ArrayList<>() : data;
        repaint();
    }

    @Override
    protected void paintComponent(Graphics graphics) {
        super.paintComponent(graphics);
        Graphics2D g2 = (Graphics2D) graphics.create();
        try {
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING,
                    RenderingHints.VALUE_TEXT_ANTIALIAS_ON);

            int width = getWidth();
            int height = getHeight();
            int left = 52;
            int right = 14;
            int top = 18;
            int bottom = 30;
            int chartWidth = Math.max(1, width - left - right);
            int chartHeight = Math.max(1, height - top - bottom);

            BigDecimal max = data.stream().map(RevenuePoint::amount)
                    .max(BigDecimal::compareTo).orElse(BigDecimal.ZERO);
            if (max.signum() == 0) {
                max = BigDecimal.valueOf(1000);
            } else {
                max = max.multiply(BigDecimal.valueOf(1.18));
            }

            g2.setFont(Theme.regular(9f));
            g2.setFont(Theme.regular(9f));
            for (int i = 0; i <= 4; i++) {
                int y = top + chartHeight - (chartHeight * i / 4);
                g2.setColor(new Color(0xEDF2F8));
                g2.setStroke(new BasicStroke(1f));
                g2.drawLine(left, y, left + chartWidth, y);
                g2.setColor(Theme.SUBTLE);
                String label = compact(max.multiply(BigDecimal.valueOf(i))
                        .divide(BigDecimal.valueOf(4), 0, RoundingMode.HALF_UP));
                g2.drawString(label, 4, y + 3);
            }

            if (data.isEmpty() || data.stream().allMatch(point -> point.amount().signum() == 0)) {
                g2.setColor(Theme.SUBTLE);
                g2.setFont(Theme.regular(12f));
                String message = "No confirmed revenue yet";
                FontMetrics fm = g2.getFontMetrics();
                g2.drawString(message, left + (chartWidth - fm.stringWidth(message)) / 2,
                        top + chartHeight / 2);
                return;
            }

            int count = data.size();
            float slot = chartWidth / (float) count;
            float barWidth = Math.min(46f, slot * 0.52f);
            DateTimeFormatter dayFormatter = DateTimeFormatter.ofPattern("dd MMM");

            for (int i = 0; i < count; i++) {
                RevenuePoint point = data.get(i);
                float x = left + slot * i + (slot - barWidth) / 2f;
                int barHeight = point.amount().signum() == 0 ? 0
                        : Math.max(4, point.amount().multiply(BigDecimal.valueOf(chartHeight))
                        .divide(max, 0, RoundingMode.HALF_UP).intValue());
                float y = top + chartHeight - barHeight;

                if (barHeight > 0) {
                    g2.setPaint(new GradientPaint(x, y, Theme.ACCENT, x, y + barHeight, Theme.PRIMARY));
                    g2.fillRoundRect(Math.round(x), Math.round(y), Math.round(barWidth), barHeight, 8, 8);
                    g2.setColor(Theme.PRIMARY);
                    g2.setFont(Theme.bold(8.5f));
                    String value = compact(point.amount());
                    FontMetrics fm = g2.getFontMetrics();
                    g2.drawString(value, Math.round(x + (barWidth - fm.stringWidth(value)) / 2f),
                            Math.round(y) - 4);
                }

                g2.setColor(Theme.MUTED);
                g2.setFont(Theme.regular(9f));
                String day = point.date().format(dayFormatter);
                FontMetrics fm = g2.getFontMetrics();
                g2.drawString(day, Math.round(x + (barWidth - fm.stringWidth(day)) / 2f),
                        top + chartHeight + 18);
            }
        } finally {
            g2.dispose();
        }
    }

    private String compact(BigDecimal amount) {
        if (amount == null) return "0";
        double value = amount.doubleValue();
        if (value >= 10_000_000) {
            return "\u20B9" + String.format("%.1f", value / 10_000_000) + "Cr";
        }
        if (value >= 100_000) {
            return "\u20B9" + String.format("%.1f", value / 100_000) + "L";
        }
        if (value >= 1_000) {
            return "\u20B9" + String.format("%.0f", value / 1_000) + "k";
        }
        return "\u20B9" + Formats.moneyPlain(amount);
    }
}
