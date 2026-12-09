package dev.vaibhavjain.salondesk.booking.dto;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

/** Booking summary shown on the customer manage link (FR9). Never exposes customer PII or other bookings. */
public record BookingView(
        String salonName,
        String salonPhone,
        String salonAddress,
        String status,
        LocalDate date,
        LocalTime time,
        Instant startsAt,
        Instant endsAt,
        String stylistName,
        List<BookedService> services,
        long totalPaise,
        boolean canCancel) {}
