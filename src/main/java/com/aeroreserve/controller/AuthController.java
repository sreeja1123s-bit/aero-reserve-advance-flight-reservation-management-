package com.aeroreserve.controller;

import com.aeroreserve.model.User;
import com.aeroreserve.service.AuthService;

/**
 * Orchestrates login and registration use-cases for the UI layer.
 */
public class AuthController {

    private final AuthService authService;

    public AuthController(AuthService authService) {
        this.authService = authService;
    }

    public User login(String email, char[] password) {
        return authService.login(email, password);
    }

    public User register(String fullName, String email, String phone,
                         char[] password, char[] confirmation) {
        return authService.register(fullName, email, phone, password, confirmation);
    }
}
