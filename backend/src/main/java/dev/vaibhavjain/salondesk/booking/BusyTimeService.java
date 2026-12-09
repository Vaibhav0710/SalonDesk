package dev.vaibhavjain.salondesk.booking;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Exposes active booking intervals for availability calculation without leaking booking details. */
@Service
public class BusyTimeService {

    public record BusyInterval(UUID staffId, Instant start, Instant end) {}

    private final BookingRepository bookings;

    public BusyTimeService(BookingRepository bookings) {
        this.bookings = bookings;
    }

    /** Active bookings (CONFIRMED or unexpired PENDING) overlapping {@code [from, to)} at {@code now}. */
    @Transactional(readOnly = true)
    public List<BusyInterval> activeBookings(
            UUID salonId, Collection<UUID> staffIds, Instant from, Instant to, Instant now) {
        if (staffIds == null || staffIds.isEmpty()) {
            return List.of();
        }
        return bookings.findActiveOverlapping(salonId, staffIds, from, to, now).stream()
                .map(b -> new BusyInterval(b.getStaffId(), b.getStartsAt(), b.getEndsAt()))
                .toList();
    }
}
