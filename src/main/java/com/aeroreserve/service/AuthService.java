package com.aeroreserve.service;

import com.aeroreserve.dao.UserDAO;
import com.aeroreserve.model.Role;
import com.aeroreserve.model.User;
import com.aeroreserve.utils.AuthException;
import com.aeroreserve.utils.PasswordHasher;
import com.aeroreserve.utils.Validators;

import java.util.Arrays;

/**
 * Registration and login use-cases.
 */
public class AuthService {

    private final UserDAO userDAO;

    public AuthService(UserDAO userDAO) {
        this.userDAO = userDAO;
    }

    /**
     * Creates a normal passenger account after validating all input and checking e-mail uniqueness.
     */
    public User register(String fullName, String email, String phone, char[] password, char[] confirmation) {
        String name = Validators.personName(fullName, "Full name");
        String normalizedEmail = Validators.email(email);
        String normalizedPhone = Validators.phone(phone);
        Validators.password(password);
        Validators.confirmPassword(password, confirmation);

        if (userDAO.existsByEmail(normalizedEmail)) {
            throw new AuthException("An account with this email already exists. Please sign in instead.");
        }

        User user = new User(name, normalizedEmail, normalizedPhone, Role.USER);
        user.setPasswordHash(PasswordHasher.hash(password));
        userDAO.insert(user);
        return user;
    }

    /**
     * Verifies credentials. A generic message is returned for both unknown accounts and bad
     * passwords to avoid revealing which e-mail addresses are registered.
     */
    public User login(String email, char[] password) {
        String normalizedEmail = Validators.email(email);
        if (password == null || password.length == 0) {
            throw new AuthException("Enter your password.");
        }
        User user = userDAO.findByEmail(normalizedEmail)
                .orElseThrow(() -> new AuthException("Invalid email or password."));
        if (!PasswordHasher.verify(password, user.getPasswordHash())) {
            throw new AuthException("Invalid email or password.");
        }
        return user;
    }

    public User findById(long id) {
        return userDAO.findById(id)
                .orElseThrow(() -> new AuthException("User account no longer exists."));
    }

    /**
     * Helper used only by the demo-data bootstrapper to create the two documented accounts.
     */
    public User createSeedUser(String fullName, String email, String phone, char[] password, Role role) {
        User user = new User(fullName, email, phone, role);
        user.setPasswordHash(PasswordHasher.hash(password));
        userDAO.insert(user);
        Arrays.fill(password, '\0');
        return user;
    }
}
