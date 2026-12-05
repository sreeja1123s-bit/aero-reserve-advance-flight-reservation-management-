package com.aeroreserve.utils;

/**
 * Wraps {@link java.sql.SQLException}s so the UI layer is not coupled to JDBC details.
 */
public class DataAccessException extends AppException {

    public DataAccessException(String message, Throwable cause) {
        super(message, cause);
    }

    public DataAccessException(String message) {
        super(message);
    }
}
