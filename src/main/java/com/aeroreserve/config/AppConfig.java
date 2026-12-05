package com.aeroreserve.config;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;

/**
 * Central application configuration.
 *
 * <p>Values are loaded from {@code /config.properties} bundled with the application and may be
 * overridden by a {@code config.properties} file placed next to the runnable jar. This keeps
 * environment-specific settings (such as the SQLite database path) out of source code.</p>
 */
public final class AppConfig {

    private static final String DEFAULT_CONFIG_RESOURCE = "/config.properties";
    private static final Properties PROPERTIES = new Properties();

    static {
        loadDefaults();
        loadExternalOverrides();
    }

    private AppConfig() {
    }

    private static void loadDefaults() {
        try (InputStream in = AppConfig.class.getResourceAsStream(DEFAULT_CONFIG_RESOURCE)) {
            if (in != null) {
                PROPERTIES.load(in);
            }
        } catch (IOException e) {
            throw new IllegalStateException("Unable to load bundled application configuration", e);
        }
    }

    private static void loadExternalOverrides() {
        Path external = Path.of("config.properties");
        if (Files.isRegularFile(external)) {
            try (InputStream in = Files.newInputStream(external)) {
                PROPERTIES.load(in);
            } catch (IOException e) {
                throw new IllegalStateException("Unable to load external config.properties", e);
            }
        }
    }

    public static String get(String key, String fallback) {
        String value = PROPERTIES.getProperty(key);
        return value == null || value.isBlank() ? fallback : value.trim();
    }

    public static int getInt(String key, int fallback) {
        try {
            return Integer.parseInt(get(key, String.valueOf(fallback)));
        } catch (NumberFormatException e) {
            return fallback;
        }
    }

    public static double getDouble(String key, double fallback) {
        try {
            return Double.parseDouble(get(key, String.valueOf(fallback)));
        } catch (NumberFormatException e) {
            return fallback;
        }
    }

    public static String appName() {
        return get("app.name", "AeroReserve");
    }

    public static String version() {
        return get("app.version", "1.0.0");
    }

    public static Path databasePath() {
        return Path.of(get("database.path", "data/aeroreserve.db")).toAbsolutePath().normalize();
    }

    public static Path ticketsDirectory() {
        return Path.of(get("tickets.dir", "tickets")).toAbsolutePath().normalize();
    }

    public static Path outboxDirectory() {
        return Path.of(get("outbox.dir", "outbox")).toAbsolutePath().normalize();
    }

    public static Path reportsDirectory() {
        return Path.of(get("reports.dir", "reports")).toAbsolutePath().normalize();
    }

    public static double taxRate() {
        return getDouble("tax.rate", 0.12d);
    }

    public static java.math.BigDecimal airportFee() {
        return java.math.BigDecimal.valueOf(getDouble("airport.fee", 250d));
    }

    public static java.math.BigDecimal businessMultiplier() {
        return java.math.BigDecimal.valueOf(getDouble("business.multiplier", 2.5d));
    }

    public static int pendingHoldMinutes() {
        return getInt("pending.hold.minutes", 15);
    }

    public static int maxPassengersPerBooking() {
        return getInt("max.passengers", 9);
    }

    public static String currencySymbol() {
        return get("currency.symbol", "\u20B9");
    }

    public static void ensureRuntimeDirectories() {
        try {
            Files.createDirectories(databasePath().getParent());
            Files.createDirectories(ticketsDirectory());
            Files.createDirectories(outboxDirectory());
            Files.createDirectories(reportsDirectory());
        } catch (IOException e) {
            throw new IllegalStateException("Unable to create application data directories", e);
        }
    }
}
