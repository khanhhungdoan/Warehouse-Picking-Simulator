package com.picksim.api.security;

import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;

import static org.assertj.core.api.Assertions.assertThat;

class LoginAttemptLimiterTest {

    private static final String ATTACKER = "192.0.2.10";

    private final TestClock clock = new TestClock();
    private final LoginAttemptLimiter limiter = new LoginAttemptLimiter(clock);

    @Test
    void blocksForFifteenMinutesAfterFiveFailures() {
        failTimes(4);
        assertThat(limiter.secondsBlocked(ATTACKER)).isZero();

        failTimes(1);
        assertThat(limiter.secondsBlocked(ATTACKER)).isEqualTo(15 * 60);
    }

    @Test
    void blockEndsAfterFifteenMinutes() {
        failTimes(5);

        clock.advance(Duration.ofMinutes(14));
        assertThat(limiter.secondsBlocked(ATTACKER)).isEqualTo(60);
        clock.advance(Duration.ofMinutes(1));
        assertThat(limiter.secondsBlocked(ATTACKER)).isZero();
    }

    @Test
    void countStartsAgainAfterTheBlock() {
        failTimes(5);
        clock.advance(Duration.ofMinutes(15));

        failTimes(1);

        assertThat(limiter.secondsBlocked(ATTACKER)).isZero();
    }

    @Test
    void slowGuessingOutsideTheWindowIsNotBlocked() {
        failTimes(4);
        clock.advance(Duration.ofMinutes(16));

        failTimes(1);

        assertThat(limiter.secondsBlocked(ATTACKER)).isZero();
    }

    @Test
    void correctPasswordResetsTheCount() {
        failTimes(4);
        limiter.recordSuccess(ATTACKER);

        failTimes(1);

        assertThat(limiter.secondsBlocked(ATTACKER)).isZero();
    }

    @Test
    void otherAddressesAreNotBlocked() {
        failTimes(5);

        assertThat(limiter.secondsBlocked("198.51.100.7")).isZero();
    }

    private void failTimes(int times) {
        for (int i = 0; i < times; i++) {
            limiter.recordFailure(ATTACKER);
        }
    }

    /** A clock that only moves when the test says so. */
    private static final class TestClock extends Clock {
        private Instant now = Instant.parse("2026-12-25T10:00:00Z");

        void advance(Duration duration) {
            now = now.plus(duration);
        }

        @Override
        public Instant instant() {
            return now;
        }

        @Override
        public ZoneId getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(ZoneId zone) {
            return this;
        }
    }
}
