package com.aeroreserve.utils;

/**
 * Authentication failure (unknown account or bad password).
 */
public class AuthException extends AppException {

    public AuthException(String message) {
        super(message);
    }
}
