package com.aeroreserve.utils;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class ValidatorsTest {

    @Test
    void normalisesEmailAndPhone() {
        assertEquals("name@example.com", Validators.email("  Name@Example.COM "));
        assertEquals("+919876543210", Validators.phone("+91 98765-43210"));
    }

    @Test
    void rejectsInvalidEmailAndPhone() {
        assertThrows(ValidationException.class, () -> Validators.email("not-an-email"));
        assertThrows(ValidationException.class, () -> Validators.phone("12345"));
    }

    @Test
    void enforcesPasswordComplexity() {
        Validators.password("Good@123".toCharArray());
        assertThrows(ValidationException.class, () -> Validators.password("short".toCharArray()));
        assertThrows(ValidationException.class, () -> Validators.password("alllowercase1".toCharArray()));
        assertThrows(ValidationException.class, () -> Validators.password("NoDigits@Here".toCharArray()));
    }

    @Test
    void acceptsKnownTestCardsAndRejectsInvalidOnes() {
        assertEquals("4111111111111111", Validators.cardNumber("4111 1111 1111 1111"));
        assertThrows(ValidationException.class, () -> Validators.cardNumber("4111111111111112"));
        assertThrows(ValidationException.class, () -> Validators.cvv("12"));
        assertThrows(ValidationException.class, () -> Validators.expiry("01/20"));
    }

    @Test
    void validatesUpiAndNames() {
        assertEquals("demo@upi", Validators.upiId(" demo@upi "));
        assertThrows(ValidationException.class, () -> Validators.upiId("invalid"));
        assertEquals("Aarav Sharma", Validators.personName("Aarav Sharma", "Name"));
        assertThrows(ValidationException.class, () -> Validators.personName("A1", "Name"));
    }
}
