package dev.vaibhavjain.salondesk.salon.dto;

import java.time.ZoneId;

/** Salon profile, timezone and booking rules read together for availability, booking and manage views. */
public record SalonBookingConfig(
        String name,
        String phone,
        String address,
        ZoneId zone,
        int slotStepMin,
        int bookingWindowDays,
        int minNoticeMin,
        boolean autoConfirm,
        int pendingExpiryMin) {}
