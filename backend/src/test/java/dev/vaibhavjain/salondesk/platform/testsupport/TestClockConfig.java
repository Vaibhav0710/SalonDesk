package dev.vaibhavjain.salondesk.platform.testsupport;

import java.time.Instant;

import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;

/** Provides a primary {@link MutableClock} starting on Monday 2026-12-14 09:00 IST. */
@TestConfiguration
public class TestClockConfig {

    public static final Instant DEFAULT_NOW = Instant.parse("2026-12-14T03:30:00Z");

    @Bean
    @Primary
    MutableClock mutableClock() {
        return new MutableClock(DEFAULT_NOW);
    }
}
