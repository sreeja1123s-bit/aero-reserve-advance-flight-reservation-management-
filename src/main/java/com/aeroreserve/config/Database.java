package com.aeroreserve.config;

import com.aeroreserve.utils.DataAccessException;

import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.sql.Statement;

/**
 * Single entry point for obtaining SQLite connections.
 *
 * <p>Every connection enables foreign keys and a busy timeout, which keeps referential integrity
 * enforced and lets concurrent Swing workers wait briefly instead of failing immediately while
 * another transaction is committing.</p>
 */
public final class Database {

    private static volatile String jdbcUrl;
    private static volatile Path databaseFile;

    private Database() {
    }

    /**
     * Initialises the JDBC URL and prepares the database file. Safe to call repeatedly in tests.
     */
    public static synchronized void initialize(Path path) throws SQLException {
        if (path == null) {
            throw new IllegalArgumentException("Database path is required");
        }
        AppConfig.ensureRuntimeDirectories();
        databaseFile = path.toAbsolutePath().normalize();
        if (databaseFile.getParent() != null) {
            try {
                java.nio.file.Files.createDirectories(databaseFile.getParent());
            } catch (java.io.IOException e) {
                throw new SQLException("Unable to create database directory", e);
            }
        }
        try {
            Class.forName("org.sqlite.JDBC");
        } catch (ClassNotFoundException e) {
            throw new IllegalStateException("SQLite JDBC driver is missing from the classpath", e);
        }
        jdbcUrl = "jdbc:sqlite:" + databaseFile;
        try (Connection connection = getConnection(); Statement statement = connection.createStatement()) {
            statement.execute("PRAGMA journal_mode=WAL");
            statement.execute("PRAGMA synchronous=NORMAL");
        }
    }

    public static Connection getConnection() throws SQLException {
        if (jdbcUrl == null) {
            throw new SQLException("Database has not been initialised. Call Database.initialize() first.");
        }
        Connection connection = DriverManager.getConnection(jdbcUrl);
        try (Statement statement = connection.createStatement()) {
            statement.execute("PRAGMA foreign_keys=ON");
            statement.execute("PRAGMA busy_timeout=5000");
        }
        return connection;
    }

    public static Path databaseFile() {
        return databaseFile;
    }

    public static boolean isInitialized() {
        return jdbcUrl != null;
    }

    /**
     * Runs work inside a single SQLite transaction, rolling back on any exception.
     */
    public static <T> T inTransaction(TransactionWork<T> work) {
        try (Connection connection = getConnection()) {
            connection.setAutoCommit(false);
            try {
                T result = work.run(connection);
                connection.commit();
                return result;
            } catch (Exception e) {
                try {
                    connection.rollback();
                } catch (SQLException rollbackFailure) {
                    e.addSuppressed(rollbackFailure);
                }
                if (e instanceof RuntimeException runtimeException) {
                    throw runtimeException;
                }
                if (e instanceof SQLException sqlException) {
                    throw new DataAccessException("Database transaction failed", sqlException);
                }
                throw new DataAccessException("Database transaction failed", e);
            }
        } catch (SQLException e) {
            throw new DataAccessException("Unable to open database connection", e);
        }
    }

    @FunctionalInterface
    public interface TransactionWork<T> {
        T run(Connection connection) throws Exception;
    }
}
