package com.aeroreserve.config;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.sql.SQLException;
import java.sql.Statement;

/**
 * Creates the SQLite schema and loads idempotent reference data.
 */
public final class SchemaInitializer {

    private static final String SCHEMA_RESOURCE = "/database/schema.sql";
    private static final String SEED_RESOURCE = "/database/seed.sql";

    private SchemaInitializer() {
    }

    public static void initialize() {
        executeScript(SCHEMA_RESOURCE);
        executeScript(SEED_RESOURCE);
    }

    private static void executeScript(String resource) {
        String sql = readResource(resource);
        try (Connection connection = Database.getConnection();
             Statement statement = connection.createStatement()) {
            for (String rawStatement : sql.split(";")) {
                String script = stripComments(rawStatement).trim();
                if (!script.isEmpty()) {
                    statement.execute(script);
                }
            }
        } catch (SQLException e) {
            throw new IllegalStateException("Failed to execute database script " + resource, e);
        }
    }

    private static String readResource(String resource) {
        try (InputStream in = SchemaInitializer.class.getResourceAsStream(resource)) {
            if (in == null) {
                throw new IllegalStateException("Missing database resource: " + resource);
            }
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new IllegalStateException("Unable to read database resource: " + resource, e);
        }
    }

    private static String stripComments(String sql) {
        StringBuilder builder = new StringBuilder();
        for (String line : sql.split("\\R")) {
            if (!line.trim().startsWith("--")) {
                builder.append(line).append('\n');
            }
        }
        return builder.toString();
    }
}
