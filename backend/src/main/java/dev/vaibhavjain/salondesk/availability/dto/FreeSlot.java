package dev.vaibhavjain.salondesk.availability.dto;

import java.time.Instant;
import java.time.LocalTime;
import java.util.List;
import java.util.UUID;

/** One available booking start time and the stylists free at that time (ordered least-busy first). */
public record FreeSlot(LocalTime time, Instant startsAt, List<UUID> staffIds) {}
