package com.aeroreserve.utils;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PasswordHasherTest {

    @Test
    void hashesAndVerifiesPassword() {
        char[] password = "Str0ng@Pass".toCharArray();
        String hash = PasswordHasher.hash(password);
        assertTrue(hash.startsWith("pbkdf2_sha256$"));
        assertTrue(PasswordHasher.verify("Str0ng@Pass".toCharArray(), hash));
        assertFalse(PasswordHasher.verify("wrong-password".toCharArray(), hash));
    }

    @Test
    void saltsEveryHashIndependently() {
        String first = PasswordHasher.hash("Same@Password1".toCharArray());
        String second = PasswordHasher.hash("Same@Password1".toCharArray());
        assertNotEquals(first, second);
        assertTrue(PasswordHasher.verify("Same@Password1".toCharArray(), first));
        assertTrue(PasswordHasher.verify("Same@Password1".toCharArray(), second));
    }

    @Test
    void rejectsMalformedStoredHash() {
        assertFalse(PasswordHasher.verify("anything".toCharArray(), "not-a-hash"));
        assertFalse(PasswordHasher.verify(null, "not-a-hash"));
        assertThrows(IllegalArgumentException.class, () -> PasswordHasher.hash(new char[0]));
    }
}
