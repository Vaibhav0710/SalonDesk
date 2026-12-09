package dev.vaibhavjain.salondesk.booking.dto;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

/** Booking confirmation returned once with the raw manage-link token (FR8, FR9). */
public record BookingConfirmation(
        String salonName,
        String status,
        LocalDate date,
        LocalTime time,
        Instant startsAt,
        Instant endsAt,
        String stylistName,
        List<BookedService> services,
        long totalPaise,
        String manageToken) {}
