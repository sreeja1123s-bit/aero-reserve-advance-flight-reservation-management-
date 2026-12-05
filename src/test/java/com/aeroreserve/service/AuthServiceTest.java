package com.aeroreserve.service;

import com.aeroreserve.TestSupport;
import com.aeroreserve.model.Role;
import com.aeroreserve.model.User;
import com.aeroreserve.utils.AuthException;
import com.aeroreserve.utils.PasswordHasher;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AuthServiceTest {

    private final AuthService authService = TestSupport.context().getAuthService();

    @Test
    void registersAndAuthenticatesPassenger() {
        User user = TestSupport.newPassenger();
        assertNotNull(user.getId());
        assertEquals(Role.USER, user.getRole());

        User signedIn = authService.login(user.getEmail(), "Test@1234".toCharArray());
        assertEquals(user.getId(), signedIn.getId());
        assertTrue(PasswordHasher.verify("Test@1234".toCharArray(), signedIn.getPasswordHash()));
    }

    @Test
    void rejectsWrongPasswordWithGenericMessage() {
        User user = TestSupport.newPassenger();
        AuthException error = assertThrows(AuthException.class,
                () -> authService.login(user.getEmail(), "Wrong@1234".toCharArray()));
        assertEquals("Invalid email or password.", error.getMessage());
    }

    @Test
    void rejectsUnknownAccount() {
        assertThrows(AuthException.class,
                () -> authService.login("does.not.exist@example.com", "Any@1234".toCharArray()));
    }

    @Test
    void refusesDuplicateEmailIgnoringCase() {
        User user = TestSupport.newPassenger();
        assertThrows(AuthException.class, () -> authService.register("Another Person",
                user.getEmail().toUpperCase(), "9876543210",
                "Test@1234".toCharArray(), "Test@1234".toCharArray()));
    }

    @Test
    void seedsDocumentedAdminAccount() {
        User admin = TestSupport.adminUser();
        assertTrue(admin.isAdmin());
        assertEquals("admin@aeroreserve.com", admin.getEmail());
    }
}
