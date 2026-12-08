package dev.vaibhavjain.salondesk.staff.dto;

import java.time.Instant;
import java.util.UUID;

public record TimeOffResponse(
        UUID id,
        Instant startsAt,
        Instant endsAt,
        String reason) {}
