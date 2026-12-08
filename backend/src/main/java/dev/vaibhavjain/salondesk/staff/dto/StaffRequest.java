package dev.vaibhavjain.salondesk.staff.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/** Input to create or update a stylist (FR4). */
public record StaffRequest(
        @NotBlank @Size(max = 100) String name,
        @Pattern(regexp = "^[6-9][0-9]{9}$") String phone,
        Boolean active,
        @Min(0) Integer displayOrder) {}
