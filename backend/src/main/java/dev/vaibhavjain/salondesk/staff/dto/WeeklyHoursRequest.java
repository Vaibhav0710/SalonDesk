package dev.vaibhavjain.salondesk.staff.dto;

import java.util.List;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;

/** Full weekly schedule replacement for a stylist. */
public record WeeklyHoursRequest(@NotNull @Valid List<HoursBlock> blocks) {}
