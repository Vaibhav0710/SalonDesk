package dev.vaibhavjain.salondesk.salon;

import java.time.ZoneId;
import java.util.Set;
import java.util.UUID;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import dev.vaibhavjain.salondesk.platform.error.ApiException;
import dev.vaibhavjain.salondesk.platform.error.NotFoundException;
import dev.vaibhavjain.salondesk.salon.dto.SalonBookingConfig;
import dev.vaibhavjain.salondesk.salon.dto.SalonSettings;

/** Reads and updates a salon's profile and booking settings (FR2). */
@Service
public class SalonSettingsService {

    private static final Logger log = LoggerFactory.getLogger(SalonSettingsService.class);
    private static final Set<Integer> ALLOWED_SLOT_STEPS = Set.of(5, 10, 15, 20, 30);

    private final SalonRepository salons;

    public SalonSettingsService(SalonRepository salons) {
        this.salons = salons;
    }

    @Transactional(readOnly = true)
    public SalonSettings get(UUID salonId) {
        return toSettings(loadSalon(salonId));
    }

    /** Returns the salon's timezone for modules that convert local times to UTC. */
    @Transactional(readOnly = true)
    public ZoneId timezone(UUID salonId) {
        return ZoneId.of(loadSalon(salonId).getTimezone());
    }

    /** Returns the salon's timezone and booking rules in one query. */
    @Transactional(readOnly = true)
    public SalonBookingConfig bookingConfig(UUID salonId) {
        Salon salon = loadSalon(salonId);
        return new SalonBookingConfig(
                salon.getName(),
                salon.getPhone(),
                salon.getAddress(),
                ZoneId.of(salon.getTimezone()),
                salon.getSlotStepMin(),
                salon.getBookingWindowDays(),
                salon.getMinNoticeMin(),
                salon.isAutoConfirm(),
                salon.getPendingExpiryMin());
    }

    @Transactional
    public SalonSettings update(UUID salonId, SalonSettings request) {
        if (!ALLOWED_SLOT_STEPS.contains(request.slotStepMin())) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "INVALID_SLOT_STEP",
                    "Slot step must be 5, 10, 15, 20 or 30 minutes.");
        }
        Salon salon = loadSalon(salonId);
        salon.updateSettings(
                request.name().trim(),
                request.phone(),
                blankToNull(request.address()),
                request.slotStepMin(),
                request.bookingWindowDays(),
                request.minNoticeMin(),
                request.autoConfirm(),
                request.pendingExpiryMin());
        log.info("Updated settings for salon {}", salonId);
        return toSettings(salon);
    }

    private Salon loadSalon(UUID salonId) {
        return salons.findById(salonId).orElseThrow(() -> new NotFoundException("Salon"));
    }

    private static SalonSettings toSettings(Salon salon) {
        return new SalonSettings(
                salon.getName(),
                salon.getPhone(),
                salon.getAddress(),
                salon.getSlotStepMin(),
                salon.getBookingWindowDays(),
                salon.getMinNoticeMin(),
                salon.isAutoConfirm(),
                salon.getPendingExpiryMin());
    }

    private static String blankToNull(String text) {
        return text == null || text.isBlank() ? null : text.trim();
    }
}
