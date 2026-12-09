package dev.vaibhavjain.salondesk.staff.dto;

import java.util.List;
import java.util.UUID;

/** Stylist summary exposed on the public booking page (no phone or internal account flags). */
public record PublicStylist(UUID id, String name, List<UUID> serviceIds) {}
