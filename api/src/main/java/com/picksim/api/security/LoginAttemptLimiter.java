package com.picksim.api.security;

import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Stops brute-force password guessing. After 5 wrong passwords from one IP address within
 * 15 minutes, that address is blocked for 15 minutes.
 *
 * <p>It blocks the IP address, not the account. Locking the account would let an attacker
 * lock out the real admin just by typing wrong passwords on purpose, which is an attack on availability.
 */
@Component
public class LoginAttemptLimiter {

    static final int MAX_FAILURES = 5;
    static final Duration WINDOW = Duration.ofMinutes(15);
    static final Duration BLOCK_TIME = Duration.ofMinutes(15);

    /** Above this many stored addresses, old entries are removed so memory cannot grow forever. */
    private static final int CLEANUP_LIMIT = 10_000;

    private record Attempts(int failures, Instant firstFailure, Instant blockedUntil) {
    }

    private final Map<String, Attempts> attemptsByAddress = new ConcurrentHashMap<>();
    private final Clock clock;

    public LoginAttemptLimiter(Clock clock) {
        this.clock = clock;
    }

    /** How many seconds this address must still wait, or 0 if it may try to log in. */
    public long secondsBlocked(String address) {
        Attempts attempts = attemptsByAddress.get(address);
        if (attempts == null || attempts.blockedUntil() == null) {
            return 0;
        }
        long millisLeft = Duration.between(clock.instant(), attempts.blockedUntil()).toMillis();
        return millisLeft <= 0 ? 0 : (millisLeft + 999) / 1000; // round up to whole seconds
    }

    public void recordFailure(String address) {
        Instant now = clock.instant();
        // compute() updates the entry in one step, so two requests at the same time cannot lose a count.
        attemptsByAddress.compute(address, (key, old) -> {
            if (old == null || hasExpired(old, now)) {
                return new Attempts(1, now, null);
            }
            int failures = old.failures() + 1;
            Instant blockedUntil = failures >= MAX_FAILURES ? now.plus(BLOCK_TIME) : null;
            return new Attempts(failures, old.firstFailure(), blockedUntil);
        });
        if (attemptsByAddress.size() > CLEANUP_LIMIT) {
            attemptsByAddress.values().removeIf(attempts -> hasExpired(attempts, now));
        }
    }

    /** A correct password starts the count again from zero. */
    public void recordSuccess(String address) {
        attemptsByAddress.remove(address);
    }

    private static boolean hasExpired(Attempts attempts, Instant now) {
        boolean windowOver = !now.isBefore(attempts.firstFailure().plus(WINDOW));
        boolean blockOver = attempts.blockedUntil() == null || !now.isBefore(attempts.blockedUntil());
        return windowOver && blockOver;
    }
}
