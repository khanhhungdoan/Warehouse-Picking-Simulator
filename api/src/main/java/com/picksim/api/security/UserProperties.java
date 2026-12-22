package com.picksim.api.security;

import org.springframework.boot.context.properties.ConfigurationProperties;

/** Passwords come from environment variables. Bad values stop the application at startup. */
@ConfigurationProperties("picksim.users")
record UserProperties(String adminPassword, String plannerPassword) {

    private static final int MIN_LENGTH = 12;
    // BCrypt reads only the first 72 bytes, so longer passwords are not supported.
    private static final int MAX_LENGTH = 72;

    UserProperties {
        check("ADMIN_PASSWORD", adminPassword);
        check("PLANNER_PASSWORD", plannerPassword);
    }

    private static void check(String variable, String password) {
        if (password == null || password.length() < MIN_LENGTH || password.length() > MAX_LENGTH) {
            throw new IllegalArgumentException(
                    variable + " must have " + MIN_LENGTH + " to " + MAX_LENGTH + " characters");
        }
    }

    /** Records print every field by default, which could put the passwords in a log. */
    @Override
    public String toString() {
        return "UserProperties[passwords hidden]";
    }
}
