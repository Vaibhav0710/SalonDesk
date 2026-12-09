package dev.vaibhavjain.salondesk.availability.dto;

import java.time.LocalDate;
import java.util.List;

/** Available start times for a salon on one date (FR7). */
public record AvailabilityResponse(LocalDate date, int durationMin, List<FreeSlot> slots) {}
