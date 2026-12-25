package com.picksim.api.security;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;

/**
 * Runs before the login check. A blocked address gets 429 Too Many Requests, even with the right
 * password, so guessing stops completely. After the login check, it records whether the password was right.
 */
class LoginRateLimitFilter extends OncePerRequestFilter {

    private final LoginAttemptLimiter limiter;

    LoginRateLimitFilter(LoginAttemptLimiter limiter) {
        this.limiter = limiter;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        // The address of the TCP connection. The X-Forwarded-For header is not used on purpose:
        // the client writes that header itself, so an attacker could put a new fake address in every request.
        String address = request.getRemoteAddr();

        long waitSeconds = limiter.secondsBlocked(address);
        if (waitSeconds > 0) {
            response.setStatus(HttpStatus.TOO_MANY_REQUESTS.value());
            response.setHeader(HttpHeaders.RETRY_AFTER, String.valueOf(waitSeconds));
            response.setContentType("application/problem+json");
            response.getWriter().write("{\"status\":429,\"title\":\"Too Many Requests\","
                    + "\"detail\":\"Too many failed logins from this address. Try again later.\"}");
            return;
        }

        chain.doFilter(request, response);

        // A request without a password is not a guess, so it is not counted.
        if (request.getHeader(HttpHeaders.AUTHORIZATION) == null) {
            return;
        }
        if (response.getStatus() == HttpStatus.UNAUTHORIZED.value()) {
            limiter.recordFailure(address);
        } else {
            limiter.recordSuccess(address); // Any other answer, even 403 or 400, means the password was right.
        }
    }
}
