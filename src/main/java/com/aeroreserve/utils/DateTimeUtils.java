package com.aeroreserve.utils;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;

/**
 * Shared conversion helpers between {@link LocalDateTime} and the textual format used by SQLite.
 * Keeping one canonical format guarantees lexicographic date comparisons and {@code date()}
 * queries behave consistently.
 */
public final class DateTimeUtils {

    public static final DateTimeFormatter DB_FORMAT =
            DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
    public static final DateTimeFormatter DISPLAY_DATE =
            DateTimeFormatter.ofPattern("dd MMM yyyy");
    public static final DateTimeFormatter DISPLAY_DATE_TIME =
            DateTimeFormatter.ofPattern("dd MMM yyyy, hh:mm a");
    public static final DateTimeFormatter DISPLAY_TIME =
            DateTimeFormatter.ofPattern("HH:mm");
    public static final DateTimeFormatter DISPLAY_TIME_12 =
            DateTimeFormatter.ofPattern("hh:mm a");
    public static final DateTimeFormatter DAY_MONTH =
            DateTimeFormatter.ofPattern("EEE, dd MMM");

    private DateTimeUtils() {
    }

    public static String toDb(LocalDateTime value) {
        return value == null ? null : value.format(DB_FORMAT);
    }

    public static String toDb(LocalDate value) {
        return value == null ? null : value.toString();
    }

    public static LocalDateTime fromDb(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        String normalized = value.length() > 19 ? value.substring(0, 19) : value;
        try {
            return LocalDateTime.parse(normalized, DB_FORMAT);
        } catch (DateTimeParseException e) {
            try {
                return LocalDateTime.parse(value);
            } catch (DateTimeParseException ignored) {
                return null;
            }
        }
    }

    public static LocalDateTime now() {
        return LocalDateTime.now().withNano(0);
    }
}
