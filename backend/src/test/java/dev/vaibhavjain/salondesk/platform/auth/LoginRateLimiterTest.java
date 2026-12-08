package dev.vaibhavjain.salondesk.platform.auth;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import java.time.Instant;

import org.junit.jupiter.api.Test;

import dev.vaibhavjain.salondesk.platform.testsupport.MutableClock;

class LoginRateLimiterTest {

    private final MutableClock clock = new MutableClock(Instant.parse("2026-12-15T04:30:00Z"));
    private final LoginRateLimiter limiter = new LoginRateLimiter(clock);

    @Test
    void allowsFiveAttemptsThenRefusesTheSixth() {
        for (int i = 0; i < 5; i++) {
            assertThat(limiter.tryAcquire("owner@x.com")).isTrue();
        }
        assertThat(limiter.tryAcquire("owner@x.com")).isFalse();
    }

    @Test
    void allowsAgainAfterFifteenMinutes() {
        useUpAttempts("owner@x.com");

        clock.advance(Duration.ofMinutes(15));

        assertThat(limiter.tryAcquire("owner@x.com")).isTrue();
    }

    @Test
    void resetClearsTheCount() {
        useUpAttempts("owner@x.com");

        limiter.reset("owner@x.com");

        assertThat(limiter.tryAcquire("owner@x.com")).isTrue();
    }

    @Test
    void eachEmailHasItsOwnLimit() {
        useUpAttempts("owner@x.com");

        assertThat(limiter.tryAcquire("other@x.com")).isTrue();
    }

    private void useUpAttempts(String email) {
        for (int i = 0; i < 6; i++) {
            limiter.tryAcquire(email);
        }
    }
}
