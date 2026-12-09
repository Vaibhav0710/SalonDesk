package dev.vaibhavjain.salondesk.staff.dto;

import java.util.UUID;

/** Active stylist summary for availability calculation. */
public record StaffCandidate(UUID id, String name, int displayOrder) {}
