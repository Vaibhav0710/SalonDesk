package dev.vaibhavjain.salondesk.catalog.dto;

import java.util.UUID;

public record ServiceResponse(
        UUID id,
        String name,
        String category,
        long pricePaise,
        int durationMin,
        boolean active) {}
