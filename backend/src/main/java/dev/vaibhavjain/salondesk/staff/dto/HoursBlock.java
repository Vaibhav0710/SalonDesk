package dev.vaibhavjain.salondesk.staff.dto;

import java.time.LocalTime;

import jakarta.validation.constraints.NotNull;

/** One working-hour block in a week. dayOfWeek follows ISO (1 = Monday .. 7 = Sunday). */
public record HoursBlock(
        int dayOfWeek,
        @NotNull LocalTime start,
        @NotNull LocalTime end) {}
