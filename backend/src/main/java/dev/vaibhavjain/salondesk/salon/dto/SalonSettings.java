package dev.vaibhavjain.salondesk.salon.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/** Editable settings for a salon (FR2). Slug and timezone cannot be edited here. */
public record SalonSettings(
        @NotBlank @Size(max = 100) String name,
        @NotBlank @Pattern(regexp = "^[6-9][0-9]{9}$") String phone,
        @Size(max = 300) String address,
        int slotStepMin,
        @Min(1) @Max(90) int bookingWindowDays,
        @Min(0) @Max(1440) int minNoticeMin,
        boolean autoConfirm,
        @Min(15) @Max(1440) int pendingExpiryMin) {}
