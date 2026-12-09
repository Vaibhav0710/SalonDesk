package dev.vaibhavjain.salondesk.salon;

import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import dev.vaibhavjain.salondesk.catalog.CatalogService;
import dev.vaibhavjain.salondesk.platform.error.NotFoundException;
import dev.vaibhavjain.salondesk.salon.dto.PublicSalonResponse;
import dev.vaibhavjain.salondesk.staff.StaffService;

/** Resolves active salons by slug and serves public booking metadata (FR6). */
@Service
public class PublicSalonService {

    private final SalonRepository salons;
    private final CatalogService catalog;
    private final StaffService staff;

    public PublicSalonService(SalonRepository salons, CatalogService catalog, StaffService staff) {
        this.salons = salons;
        this.catalog = catalog;
        this.staff = staff;
    }

    /** Returns the id of an active salon for {@code slug}, or 404 for unknown or suspended salons. */
    @Transactional(readOnly = true)
    public UUID activeSalonId(String slug) {
        return loadActiveSalon(slug).getId();
    }

    @Transactional(readOnly = true)
    public PublicSalonResponse getPublicSalon(String slug) {
        Salon salon = loadActiveSalon(slug);
        UUID salonId = salon.getId();
        return new PublicSalonResponse(
                salon.getName(),
                salon.getPhone(),
                salon.getAddress(),
                salon.getTimezone(),
                salon.getBookingWindowDays(),
                catalog.listActive(salonId),
                staff.activeStylistsForBooking(salonId));
    }

    private Salon loadActiveSalon(String slug) {
        return salons.findBySlug(slug)
                .filter(salon -> salon.getStatus() == SalonStatus.ACTIVE)
                .orElseThrow(() -> new NotFoundException("Salon"));
    }
}
