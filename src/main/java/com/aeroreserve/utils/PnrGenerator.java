package com.aeroreserve.utils;

import java.security.SecureRandom;

/**
 * Generates human-friendly, hard-to-guess booking references (PNRs).
 *
 * <p>Confusing characters (0/O and 1/I) are excluded so passengers can read a PNR over the phone.
 * Uniqueness is additionally enforced by the database's UNIQUE constraint on {@code bookings.pnr}.</p>
 */
public final class PnrGenerator {

    private static final String ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789";
    private static final SecureRandom RANDOM = new SecureRandom();
    private static final int RANDOM_LENGTH = 6;

    private PnrGenerator() {
    }

    public static String generate() {
        StringBuilder builder = new StringBuilder("AR");
        for (int i = 0; i < RANDOM_LENGTH; i++) {
            builder.append(ALPHABET.charAt(RANDOM.nextInt(ALPHABET.length())));
        }
        return builder.toString();
    }
}
