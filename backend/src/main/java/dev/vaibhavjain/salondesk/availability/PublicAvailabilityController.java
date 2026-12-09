package dev.vaibhavjain.salondesk.availability;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import dev.vaibhavjain.salondesk.availability.dto.AvailabilityResponse;
import dev.vaibhavjain.salondesk.salon.PublicSalonService;

/** Public availability endpoint for customer booking (FR7). */
@RestController
@RequestMapping("/api/public/salons/{slug}/availability")
public class PublicAvailabilityController {

    private final PublicSalonService publicSalons;
    private final AvailabilityService availability;

    public PublicAvailabilityController(PublicSalonService publicSalons, AvailabilityService availability) {
        this.publicSalons = publicSalons;
        this.availability = availability;
    }

    @GetMapping
    public AvailabilityResponse get(
            @PathVariable String slug,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date,
            @RequestParam("services") List<UUID> services,
            @RequestParam(value = "staff", required = false) UUID staff) {
        UUID salonId = publicSalons.activeSalonId(slug);
        return availability.freeSlots(salonId, date, services, staff);
    }
}
