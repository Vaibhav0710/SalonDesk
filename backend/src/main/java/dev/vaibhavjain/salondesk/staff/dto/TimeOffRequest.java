package dev.vaibhavjain.salondesk.staff.dto;

import java.time.LocalDateTime;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** Time-off range in the salon's local timezone. */
public record TimeOffRequest(
        @NotNull LocalDateTime startsAt,
        @NotNull LocalDateTime endsAt,
        @Size(max = 200) String reason) {}
