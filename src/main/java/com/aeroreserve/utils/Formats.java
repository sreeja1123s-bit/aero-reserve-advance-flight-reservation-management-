package com.aeroreserve.utils;

import java.math.BigDecimal;
import java.text.DecimalFormat;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

/**
 * Presentation helpers for money, dates and durations. Kept in one place so the whole
 * application displays values consistently.
 */
public final class Formats {

    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("dd MMM yyyy");
    private static final DateTimeFormatter DATE_WITH_DAY = DateTimeFormatter.ofPattern("EEE, dd MMM yyyy");
    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("HH:mm");
    private static final DateTimeFormatter DATE_TIME = DateTimeFormatter.ofPattern("dd MMM yyyy, hh:mm a");

    private Formats() {
    }

    public static String money(BigDecimal amount) {
        BigDecimal value = amount == null ? BigDecimal.ZERO : amount;
        DecimalFormat format = new DecimalFormat("#,##0.00");
        return "\u20B9" + format.format(value);
    }

    public static String moneyPlain(BigDecimal amount) {
        BigDecimal value = amount == null ? BigDecimal.ZERO : amount;
        DecimalFormat format = new DecimalFormat("#,##0.00");
        return format.format(value);
    }

    public static String date(LocalDate date) {
        return date == null ? "-" : DATE.format(date);
    }

    public static String date(LocalDateTime dateTime) {
        return dateTime == null ? "-" : DATE.format(dateTime);
    }

    public static String dateWithDay(LocalDateTime dateTime) {
        return dateTime == null ? "-" : DATE_WITH_DAY.format(dateTime);
    }

    public static String time(LocalDateTime dateTime) {
        return dateTime == null ? "--:--" : TIME.format(dateTime);
    }

    public static String dateTime(LocalDateTime dateTime) {
        return dateTime == null ? "-" : DATE_TIME.format(dateTime);
    }

    public static String duration(int minutes) {
        int hours = minutes / 60;
        int mins = minutes % 60;
        if (hours == 0) {
            return mins + "m";
        }
        return hours + "h" + (mins == 0 ? "" : " " + mins + "m");
    }

    public static String percent(double rate) {
        return Math.round(rate * 100) + "%";
    }

    public static String initials(String name) {
        if (name == null || name.isBlank()) {
            return "AR";
        }
        String[] parts = name.trim().split("\\s+");
        if (parts.length == 1) {
            return parts[0].substring(0, Math.min(2, parts[0].length())).toUpperCase();
        }
        return (parts[0].charAt(0) + "" + parts[parts.length - 1].charAt(0)).toUpperCase();
    }

    public static String truncate(String value, int max) {
        if (value == null) return "";
        return value.length() <= max ? value : value.substring(0, max - 1) + "\u2026";
    }
}
