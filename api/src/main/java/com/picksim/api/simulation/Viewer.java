package com.picksim.api.simulation;

import org.springframework.security.core.Authentication;

/** Who is asking to read saved runs. Admins may read every run, everyone else only their own. */
record Viewer(String username, boolean admin) {

    static Viewer of(Authentication authentication) {
        boolean admin = authentication.getAuthorities().stream()
                .anyMatch(authority -> "ROLE_ADMIN".equals(authority.getAuthority()));
        return new Viewer(authentication.getName(), admin);
    }
}
