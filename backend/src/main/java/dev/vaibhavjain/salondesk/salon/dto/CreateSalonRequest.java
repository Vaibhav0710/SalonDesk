package dev.vaibhavjain.salondesk.salon.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/** What the platform admin enters to set up a salon. Timezone is optional (default Asia/Kolkata). */
public record CreateSalonRequest(
        @NotBlank @Size(max = 100) String name,
        @NotBlank @Size(min = 3, max = 40) @Pattern(regexp = "^[a-z0-9]+(-[a-z0-9]+)*$") String slug,
        @NotBlank @Pattern(regexp = "^[6-9][0-9]{9}$") String phone,
        @Size(max = 300) String address,
        String timezone,
        @NotBlank @Email @Size(max = 254) String ownerEmail,
        @NotBlank @Size(max = 100) String ownerName) {}
