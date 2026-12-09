package dev.vaibhavjain.salondesk.booking;

import java.time.Clock;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/** Expires overdue pending bookings every minute (FR10). Disabled in integration tests. */
@Component
@ConditionalOnProperty(name = "salondesk.jobs.enabled", havingValue = "true", matchIfMissing = true)
public class PendingExpiryJob {

    private static final Logger log = LoggerFactory.getLogger(PendingExpiryJob.class);

    private final BookingService bookings;
    private final Clock clock;

    public PendingExpiryJob(BookingService bookings, Clock clock) {
        this.bookings = bookings;
        this.clock = clock;
    }

    @Scheduled(fixedDelayString = "PT1M")
    public void run() {
        int expired = bookings.expireOverdue(clock.instant());
        if (expired > 0) {
            log.info("Expired {} overdue pending bookings", expired);
        }
    }
}
