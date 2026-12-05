package com.aeroreserve.utils;

/**
 * Thrown when user supplied input violates a business rule or validation constraint.
 */
public class ValidationException extends AppException {

    public ValidationException(String message) {
        super(message);
    }
}
