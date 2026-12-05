package com.aeroreserve.web;

import com.aeroreserve.AppContext;
import com.aeroreserve.model.User;

import java.security.SecureRandom;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.HexFormat;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/**
 * In-memory browser sessions for the embedded web console. A random, HTTP-only cookie identifies
 * the signed-in user; the raw password is never stored.
 */
final class WebSessions {

    static final String COOKIE = "AERORESERVE_SESSION";
    private static final long LIFETIME_HOURS = 12;

    private final Map<String, Session> sessions = new ConcurrentHashMap<>();
    private final SecureRandom random = new SecureRandom();

    record Session(User user, Instant expiresAt) {
    }

    String create(User user) {
        byte[] bytes = new byte[32];
        random.nextBytes(bytes);
        String token = HexFormat.of().formatHex(bytes);
        sessions.put(token, new Session(user, Instant.now().plus(LIFETIME_HOURS, ChronoUnit.HOURS)));
        return token;
    }

    Optional<User> user(String token) {
        if (token == null || token.isBlank()) {
            return Optional.empty();
        }
        Session session = sessions.get(token);
        if (session == null) {
            return Optional.empty();
        }
        if (session.expiresAt().isBefore(Instant.now())) {
            sessions.remove(token);
            return Optional.empty();
        }
        return Optional.of(session.user());
    }

    void destroy(String token) {
        if (token != null) {
            sessions.remove(token);
        }
    }

    /** Extracts the session token from a Cookie header. */
    static String tokenFromCookie(String cookieHeader) {
        if (cookieHeader == null || cookieHeader.isBlank()) {
            return null;
        }
        for (String part : cookieHeader.split(";")) {
            String[] pair = part.trim().split("=", 2);
            if (pair.length == 2 && COOKIE.equals(pair[0])) {
                return pair[1];
            }
        }
        return null;
    }
}
