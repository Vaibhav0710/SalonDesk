package dev.vaibhavjain.salondesk.salon.dto;

import java.util.List;

import dev.vaibhavjain.salondesk.catalog.dto.ServiceResponse;
import dev.vaibhavjain.salondesk.staff.dto.PublicStylist;

/** Public salon details shown on the customer booking page (FR6). */
public record PublicSalonResponse(
        String name,
        String phone,
        String address,
        String timezone,
        int bookingWindowDays,
        List<ServiceResponse> services,
        List<PublicStylist> stylists) {}
