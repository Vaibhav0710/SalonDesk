package dev.vaibhavjain.salondesk.booking.dto;

/** Service snapshot shown in booking confirmation and manage views. */
public record BookedService(String name, long pricePaise, int durationMin) {}
