package com.menuplanner.security;

import java.nio.charset.StandardCharsets;
import java.util.Optional;

public final class PasswordRules {

    private static final int MIN_LENGTH = 8;
    private static final int MAX_BYTES = 72; // BCrypt can't use more than this

    private PasswordRules() {}

    /** Returns what's wrong with the password, or empty if it's fine. */
    public static Optional<String> problemWith(String password, String name, String email) {
        if (password == null || password.length() < MIN_LENGTH) {
            return Optional.of("Use at least " + MIN_LENGTH + " characters.");
        }
        if (password.getBytes(StandardCharsets.UTF_8).length > MAX_BYTES) {
            return Optional.of("That password is too long. Use " + MAX_BYTES + " characters or fewer.");
        }
        if (password.chars().noneMatch(Character::isUpperCase)) return Optional.of("Include an uppercase letter.");
        if (password.chars().noneMatch(Character::isLowerCase)) return Optional.of("Include a lowercase letter.");
        if (password.chars().noneMatch(Character::isDigit)) return Optional.of("Include a number.");
        String emailName = email == null ? null : email.split("@", 2)[0];
        if (contains(password, name) || contains(password, emailName)) {
            return Optional.of("Don't include your name or email.");
        }
        return Optional.empty();
    }

    private static boolean contains(String password, String part) {
        return part != null && part.trim().length() >= 3
                && password.toLowerCase().contains(part.trim().toLowerCase());
    }
}