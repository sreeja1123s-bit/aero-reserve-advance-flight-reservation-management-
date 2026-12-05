package com.aeroreserve.dao;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;

/**
 * Small JDBC helpers shared by the DAOs.
 */
public final class DaoUtils {

    private DaoUtils() {
    }

    public static BigDecimal money(ResultSet rs, String column) throws SQLException {
        return BigDecimal.valueOf(rs.getDouble(column)).setScale(2, RoundingMode.HALF_UP);
    }

    public static BigDecimal nullableMoney(ResultSet rs, String column) throws SQLException {
        double value = rs.getDouble(column);
        if (rs.wasNull()) {
            return null;
        }
        return BigDecimal.valueOf(value).setScale(2, RoundingMode.HALF_UP);
    }

    public static Long nullableLong(ResultSet rs, String column) throws SQLException {
        long value = rs.getLong(column);
        return rs.wasNull() ? null : value;
    }

    public static long insertAndReturnId(PreparedStatement statement) throws SQLException {
        try (ResultSet keys = statement.getGeneratedKeys()) {
            if (keys.next()) {
                return keys.getLong(1);
            }
        }
        throw new SQLException("Insert did not return a generated key");
    }

    public static void closeQuietly(AutoCloseable closeable) {
        if (closeable == null) return;
        try {
            closeable.close();
        } catch (Exception ignored) {
            // best effort cleanup
        }
    }

    public static Statement createStatement(ResultSet rs) throws SQLException {
        return rs.getStatement();
    }
}
