package dev.vaibhavjain.salondesk.booking;

import java.time.Instant;

/** Lifecycle states of an appointment. */
public enum BookingStatus {
    PENDING,
    CONFIRMED,
    COMPLETED,
    NO_SHOW,
    CANCELLED,
    EXPIRED;

    /** Whether this booking still holds the slot and counts toward active booking limits at {@code now}. */
    public boolean isActiveAt(Instant expiresAt, Instant now) {
        return this == CONFIRMED
                || (this == PENDING && expiresAt != null && expiresAt.isAfter(now));
    }

    /** Whether a customer can cancel a booking in this state (before notice checks). */
    public boolean isCustomerCancellable() {
        return this == PENDING || this == CONFIRMED;
    }
}
