package dev.vaibhavjain.salondesk.staff.dto;

import java.util.List;
import java.util.UUID;

/** Stylist summary returned to the salon owner, including linked services, weekly hours and login presence. */
public record StaffResponse(
        UUID id,
        String name,
        String phone,
        boolean active,
        int displayOrder,
        List<UUID> serviceIds,
        List<HoursBlock> weeklyHours,
        boolean hasLogin) {}
