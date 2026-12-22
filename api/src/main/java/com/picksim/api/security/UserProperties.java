package com.picksim.api.security;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.nio.charset.StandardCharsets;

/** Passwords come from environment variables. Bad values stop the application at startup. */
@ConfigurationProperties("picksim.users")
record UserProperties(String adminPassword, String plannerPassword) {

    private static final int MIN_CHARACTERS = 12;
    // BCrypt reads only the first 72 bytes and ignores the rest. Letters such as "ä" take two bytes
    // in UTF-8, so the limit is checked in bytes, not characters.
    private static final int MAX_BYTES = 72;

    UserProperties {
        check("ADMIN_PASSWORD", adminPassword);
        check("PLANNER_PASSWORD", plannerPassword);
    }

    private static void check(String variable, String password) {
        if (password == null || password.length() < MIN_CHARACTERS) {
            throw new IllegalArgumentException(variable + " must have at least " + MIN_CHARACTERS + " characters");
        }
        if (password.getBytes(StandardCharsets.UTF_8).length > MAX_BYTES) {
            throw new IllegalArgumentException(variable + " must be at most " + MAX_BYTES + " bytes in UTF-8");
        }
    }

    /** Records print every field by default, which could put the passwords in a log. */
    @Override
    public String toString() {
        return "UserProperties[passwords hidden]";
    }
}
