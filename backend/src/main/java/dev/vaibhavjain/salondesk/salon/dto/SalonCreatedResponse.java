package dev.vaibhavjain.salondesk.salon.dto;

import java.util.UUID;

/** The temporary password is shown once, here, so the admin can hand it to the owner. It is never stored in plain. */
public record SalonCreatedResponse(UUID salonId, String slug, String ownerEmail, String temporaryPassword) {}
