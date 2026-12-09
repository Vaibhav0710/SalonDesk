package dev.vaibhavjain.salondesk.booking.dto;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.UUID;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/** Online booking payload from the public booking flow (FR8). Price/status/salon come from the server. */
public record CreateBookingRequest(
        @NotEmpty @Size(min = 1, max = 5) List<UUID> serviceIds,
        UUID staffId,
        @NotNull LocalDate date,
        @NotNull LocalTime time,
        @NotBlank @Size(min = 1, max = 80) String customerName,
        @NotBlank @Pattern(regexp = "^[6-9][0-9]{9}$") String phone,
        @Size(max = 300) String notes) {}
