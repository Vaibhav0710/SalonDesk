package dev.vaibhavjain.salondesk.platform.auth.dto;

import java.util.UUID;

/** Who is logged in. salonId and role are null for the platform admin. */
public record MeResponse(
        UUID userId,
        String email,
        String fullName,
        boolean platformAdmin,
        boolean mustChangePassword,
        UUID salonId,
        String role) {}
